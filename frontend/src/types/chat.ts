export interface ChatAnswer {
  response: string;
  citations: string[];
}

export interface ChatTurn {
  role: "user" | "assistant";
  content: string;
}

export interface ChatMessage {
  id: string;
  sender: "user" | "bot";
  text: string;
  /** ISO 8601. */
  createdAt: string;
  citations?: string[];
  /** The assistant could not be reached; the text says so and is not an answer. */
  failed?: boolean;
  /** The visitor has already sent feedback on this answer. */
  rated?: boolean;
}

export interface ChatSession {
  id: string;
  title: string;
  updatedAt: string;
  messages: ChatMessage[];
}
