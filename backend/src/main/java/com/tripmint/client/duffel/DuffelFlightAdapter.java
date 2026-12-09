package com.tripmint.client.duffel;

import com.tripmint.client.FlightProvider;
import com.tripmint.exception.ExternalProviderException;
import com.tripmint.exception.ProviderTimeoutException;
import com.tripmint.model.FlightOffer;
import com.tripmint.model.FlightSearchRequest;
import com.tripmint.model.FlightSegment;
import com.tripmint.model.FlightSlice;
import com.tripmint.model.SliceDirection;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component("rawFlightProvider")
@ConditionalOnProperty(name = "tripmint.flight-provider.type", havingValue = "duffel")
public class DuffelFlightAdapter implements FlightProvider {

	private static final String PROVIDER_NAME = "duffel";

	private final RestClient duffelRestClient;
	private final DuffelProperties properties;

	public DuffelFlightAdapter(
			@Qualifier("duffelRestClient") RestClient duffelRestClient,
			DuffelProperties properties) {
		this.duffelRestClient = duffelRestClient;
		this.properties = properties;
	}

	@Override
	public String providerName() {
		return PROVIDER_NAME;
	}

	@Override
	public List<FlightOffer> searchFlights(FlightSearchRequest request) {
		DuffelOfferRequestPayload payload = buildRequestPayload(request);

		try {
			DuffelOfferResponsePayload response = duffelRestClient.post()
					.uri(uriBuilder -> uriBuilder
							.path("/air/offer_requests")
							.queryParam("return_offers", true)
							.queryParam("supplier_timeout", properties.supplierTimeoutMs())
							.build())
					.body(payload)
					.retrieve()
					.body(DuffelOfferResponsePayload.class);
			return mapResponse(response);
		} catch (RestClientResponseException ex) {
			int status = ex.getStatusCode().value();
			if (status == HttpStatus.REQUEST_TIMEOUT.value() || status == HttpStatus.GATEWAY_TIMEOUT.value()) {
				throw new ProviderTimeoutException("Duffel API timed out with HTTP " + status, ex);
			}
			throw new ExternalProviderException("Duffel API returned HTTP " + status, ex);
		} catch (ResourceAccessException ex) {
			if (isTimeoutCause(ex)) {
				throw new ProviderTimeoutException("Timed out while calling Duffel API", ex);
			}
			throw new ExternalProviderException("Network error while calling Duffel API", ex);
		} catch (RestClientException ex) {
			throw new ExternalProviderException("Failed to deserialize or read Duffel API response", ex);
		}
	}

	DuffelOfferRequestPayload buildRequestPayload(FlightSearchRequest request) {
		List<DuffelOfferRequestPayload.Slice> slices = new ArrayList<>();
		slices.add(new DuffelOfferRequestPayload.Slice(
				request.origin(),
				request.destination(),
				request.departureDate().toString()));
		if (request.returnDate() != null) {
			slices.add(new DuffelOfferRequestPayload.Slice(
					request.destination(),
					request.origin(),
					request.returnDate().toString()));
		}

		List<DuffelOfferRequestPayload.Passenger> passengers = IntStream.range(0, request.passengers())
				.mapToObj(i -> new DuffelOfferRequestPayload.Passenger("adult"))
				.toList();

		return new DuffelOfferRequestPayload(new DuffelOfferRequestPayload.Data(
				slices,
				passengers,
				request.cabinClass().toDuffelValue(),
				request.maxStops()));
	}

	List<FlightOffer> mapResponse(DuffelOfferResponsePayload response) {
		if (response == null || response.data() == null || response.data().offers() == null) {
			return List.of();
		}
		return response.data().offers().stream()
				.map(this::mapOffer)
				.toList();
	}

	private FlightOffer mapOffer(DuffelOfferResponsePayload.Offer rawOffer) {
		BigDecimal totalAmount = parseAmount(rawOffer.totalAmount());
		String currency = rawOffer.totalCurrency() != null ? rawOffer.totalCurrency() : "EUR";
		String airlineCode = rawOffer.owner() != null && rawOffer.owner().iataCode() != null
				? rawOffer.owner().iataCode()
				: "??";
		String airlineName = rawOffer.owner() != null && rawOffer.owner().name() != null
				? rawOffer.owner().name()
				: "Unknown Airline";
		Instant expiresAt = parseInstant(rawOffer.expiresAt());

		List<DuffelOfferResponsePayload.Slice> rawSlices = rawOffer.slices() != null ? rawOffer.slices() : List.of();
		List<FlightSlice> mappedSlices = new ArrayList<>(rawSlices.size());
		for (int i = 0; i < rawSlices.size(); i++) {
			SliceDirection direction = i == 0 ? SliceDirection.OUTBOUND : SliceDirection.INBOUND;
			mappedSlices.add(mapSlice(rawSlices.get(i), direction, airlineCode, airlineName));
		}

		return new FlightOffer(
				rawOffer.id(),
				PROVIDER_NAME,
				totalAmount,
				currency,
				airlineCode,
				airlineName,
				expiresAt,
				List.copyOf(mappedSlices));
	}

	private FlightSlice mapSlice(
			DuffelOfferResponsePayload.Slice rawSlice,
			SliceDirection direction,
			String fallbackCarrierCode,
			String fallbackCarrierName) {
		List<DuffelOfferResponsePayload.Segment> rawSegments =
				rawSlice.segments() != null ? rawSlice.segments() : List.of();
		List<FlightSegment> segments = rawSegments.stream()
				.map(seg -> mapSegment(seg, fallbackCarrierCode, fallbackCarrierName))
				.toList();

		String origin = rawSlice.origin() != null && rawSlice.origin().iataCode() != null
				? rawSlice.origin().iataCode()
				: (!segments.isEmpty() ? segments.getFirst().origin() : "");
		String destination = rawSlice.destination() != null && rawSlice.destination().iataCode() != null
				? rawSlice.destination().iataCode()
				: (!segments.isEmpty() ? segments.getLast().destination() : "");
		LocalDateTime departureAt = !segments.isEmpty() ? segments.getFirst().departureAt() : null;
		LocalDateTime arrivalAt = !segments.isEmpty() ? segments.getLast().arrivalAt() : null;

		int durationMinutes = parseDurationMinutes(rawSlice.duration());
		if (durationMinutes == 0 && !segments.isEmpty()) {
			durationMinutes = segments.stream().mapToInt(FlightSegment::durationMinutes).sum();
		}
		int stops = Math.max(0, segments.size() - 1);

		return new FlightSlice(
				direction,
				origin,
				destination,
				departureAt,
				arrivalAt,
				durationMinutes,
				stops,
				segments);
	}

	private FlightSegment mapSegment(
			DuffelOfferResponsePayload.Segment rawSegment,
			String fallbackCarrierCode,
			String fallbackCarrierName) {
		String origin = rawSegment.origin() != null ? rawSegment.origin().iataCode() : "";
		String destination = rawSegment.destination() != null ? rawSegment.destination().iataCode() : "";
		LocalDateTime departureAt = parseLocalDateTime(rawSegment.departingAt());
		LocalDateTime arrivalAt = parseLocalDateTime(rawSegment.arrivingAt());
		int durationMinutes = parseDurationMinutes(rawSegment.duration());
		if (durationMinutes == 0 && departureAt != null && arrivalAt != null) {
			durationMinutes = (int) Math.max(0, Duration.between(departureAt, arrivalAt).toMinutes());
		}

		String marketingCode = rawSegment.marketingCarrier() != null && rawSegment.marketingCarrier().iataCode() != null
				? rawSegment.marketingCarrier().iataCode()
				: fallbackCarrierCode;
		String marketingName = rawSegment.marketingCarrier() != null && rawSegment.marketingCarrier().name() != null
				? rawSegment.marketingCarrier().name()
				: fallbackCarrierName;
		String operatingName = rawSegment.operatingCarrier() != null && rawSegment.operatingCarrier().name() != null
				? rawSegment.operatingCarrier().name()
				: marketingName;
		String flightNumber = buildFlightNumber(marketingCode, rawSegment.marketingCarrierFlightNumber());

		return new FlightSegment(
				origin,
				destination,
				departureAt,
				arrivalAt,
				durationMinutes,
				marketingCode,
				marketingName,
				operatingName,
				flightNumber);
	}

	static int parseDurationMinutes(String isoDuration) {
		if (isoDuration == null || isoDuration.isBlank()) {
			return 0;
		}
		try {
			return (int) Math.max(0, Duration.parse(isoDuration.trim()).toMinutes());
		} catch (DateTimeParseException ex) {
			return 0;
		}
	}

	private static BigDecimal parseAmount(String amount) {
		if (amount == null || amount.isBlank()) {
			throw new ExternalProviderException("Duffel offer is missing total_amount");
		}
		try {
			return new BigDecimal(amount.trim());
		} catch (NumberFormatException ex) {
			throw new ExternalProviderException("Invalid total_amount returned by Duffel: " + amount, ex);
		}
	}

	private static Instant parseInstant(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return OffsetDateTime.parse(value.trim()).toInstant();
		} catch (DateTimeParseException ex) {
			return null;
		}
	}

	private static LocalDateTime parseLocalDateTime(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String trimmed = value.trim();
		try {
			return LocalDateTime.parse(trimmed);
		} catch (DateTimeParseException ex) {
			try {
				return OffsetDateTime.parse(trimmed).toLocalDateTime();
			} catch (DateTimeParseException ignored) {
				return null;
			}
		}
	}

	private static String buildFlightNumber(String carrierCode, String rawNumber) {
		if (rawNumber == null || rawNumber.isBlank()) {
			return carrierCode;
		}
		String number = rawNumber.trim();
		if (carrierCode != null && !carrierCode.isBlank() && !number.startsWith(carrierCode)) {
			return carrierCode + number;
		}
		return number;
	}

	private static boolean isTimeoutCause(Throwable ex) {
		Throwable current = ex;
		while (current != null) {
			if (current instanceof HttpTimeoutException || current instanceof SocketTimeoutException) {
				return true;
			}
			current = current.getCause();
		}
		return false;
	}
}
