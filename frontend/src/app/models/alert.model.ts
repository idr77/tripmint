export interface AlertItem {
  readonly id: number;
  readonly savedSearchId: number;
  readonly savedSearchLabel: string | null;
  readonly origin: string | null;
  readonly destination: string | null;
  readonly departureDate: string | null;
  readonly returnDate: string | null;
  readonly targetPrice: number;
  readonly observedPrice: number;
  readonly currency: string;
  readonly airlineName: string | null;
  readonly read: boolean;
  readonly triggeredAt: string;
}

export interface AlertListResponse {
  readonly unreadCount: number;
  readonly alerts: readonly AlertItem[];
}
