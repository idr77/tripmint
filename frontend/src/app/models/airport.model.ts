export interface AirportSuggestion {
  readonly iataCode: string;
  readonly name: string;
  readonly cityName: string;
  readonly countryCode: string;
}

export type PlaceType = 'CITY' | 'AIRPORT' | 'TRAIN_STATION' | 'BUS_STATION';

export interface PlaceSuggestion {
  readonly code: string;
  readonly name: string;
  readonly cityName: string;
  readonly countryCode: string;
  readonly type: PlaceType;
}
