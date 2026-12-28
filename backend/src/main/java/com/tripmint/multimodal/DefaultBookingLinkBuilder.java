package com.tripmint.multimodal;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class DefaultBookingLinkBuilder implements BookingLinkBuilder {

	@Override
	public List<BookingLink> buildLinks(
			TripCompareRequest request,
			TransportOption option,
			Optional<StayEstimate> stayEstimate) {
		List<BookingLink> links = new ArrayList<>();
		switch (option.mode()) {
			case FLIGHT -> {
				String nativeUrl = option instanceof FlightTransportOption f && f.bookingUrl() != null && !f.bookingUrl().isBlank()
						? f.bookingUrl()
						: null;
				if (nativeUrl != null) {
					String partner = nativeUrl.contains("aviasales.com") ? "Aviasales" : "Google Flights";
					links.add(new BookingLink(partner, "Voir & réserver le vol", nativeUrl));
				} else {
					String query = request.returnDate() == null
							? "Flights from %s to %s on %s".formatted(request.origin(), request.destination(), request.departureDate())
							: "Flights from %s to %s on %s through %s".formatted(
									request.origin(), request.destination(), request.departureDate(), request.returnDate());
					String url = UriComponentsBuilder
							.fromUriString("https://www.google.com/travel/flights")
							.queryParam("q", query)
							.build()
							.encode()
							.toUriString();
					links.add(new BookingLink("Google Flights", "Voir & réserver le vol", url));
				}
			}
			case TRAIN -> {
				String url = UriComponentsBuilder
						.fromUriString("https://www.thetrainline.com/book/results")
						.queryParam("origin", request.origin())
						.queryParam("destination", request.destination())
						.queryParam("outwardDate", request.departureDate() + "T08:00")
						.build()
						.encode()
						.toUriString();
				links.add(new BookingLink("Trainline", "Voir & réserver le train", url));
			}
			case BUS -> {
				String url = UriComponentsBuilder
						.fromUriString("https://www.omio.fr/search")
						.queryParam("from", request.origin())
						.queryParam("to", request.destination())
						.queryParam("departureDate", request.departureDate())
						.build()
						.encode()
						.toUriString();
				links.add(new BookingLink("Omio", "Voir & réserver le bus", url));
			}
		}

		if (stayEstimate.isPresent() && request.returnDate() != null) {
			String hotelUrl = UriComponentsBuilder
					.fromUriString("https://www.booking.com/searchresults.html")
					.queryParam("ss", request.destination())
					.queryParam("checkin", request.departureDate())
					.queryParam("checkout", request.returnDate())
					.queryParam("group_adults", request.passengers())
					.build()
					.encode()
					.toUriString();
			links.add(new BookingLink("Booking.com", "Voir les hébergements", hotelUrl));
		}
		return List.copyOf(links);
	}
}
