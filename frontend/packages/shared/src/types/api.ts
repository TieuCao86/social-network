export interface ApiResponse<T> {
    success: boolean;
    code: string;
    message: string;
    data?: T;
    timestamp: string;
}

export interface PageResponse<T> {
    content: T[];

    totalElements: number;
    totalPages: number;

    size: number;
    number: number;

    first: boolean;
    last: boolean;
    empty: boolean;
}

export interface CursorPage<T> {
  items: T[];
  nextCursor: string | null;
  hasNext: boolean;
}