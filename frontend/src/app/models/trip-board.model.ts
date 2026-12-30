export interface TripBoardItem {
  readonly id: number;
  readonly label: string;
  readonly mode: string;
  readonly origin: string;
  readonly destination: string;
  readonly departureDate: string;
  readonly returnDate: string | null;
  readonly carrierName: string;
  readonly totalPrice: number;
  readonly currency: string;
  readonly durationMinutes: number;
  readonly stops: number;
  readonly co2Kg: number | null;
  readonly bookingUrl: string | null;
  readonly createdAt: string;
}

export interface TripBoard {
  readonly id: number;
  readonly title: string;
  readonly shareToken: string;
  readonly createdAt: string;
  readonly items: readonly TripBoardItem[];
}

export interface CreateBoardRequest {
  readonly title: string;
}

export interface AddBoardItemRequest {
  readonly label: string;
  readonly mode: string;
  readonly origin: string;
  readonly destination: string;
  readonly departureDate: string;
  readonly returnDate: string | null;
  readonly carrierName: string;
  readonly totalPrice: number;
  readonly currency?: string;
  readonly durationMinutes: number;
  readonly stops: number;
  readonly co2Kg?: number | null;
  readonly bookingUrl?: string | null;
}
