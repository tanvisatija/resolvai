"use client";

import { useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import type { QueryClient } from "@tanstack/react-query";

export const WS_URL =
  process.env.NEXT_PUBLIC_WS_URL ?? "ws://localhost:3001/ws/notifications";

export type WsConnectionState = "connecting" | "connected" | "disconnected";

export interface WsEvent {
  type: string;
  ticketId?: string;
  notificationId?: string;
  payload?: Record<string, unknown>;
}

type TokenGetter = () => string | null;

let tokenGetter: TokenGetter = () => null;

export function configureWsAuth(getter: TokenGetter) {
  tokenGetter = getter;
}

function handleEvent(queryClient: QueryClient, event: WsEvent) {
  switch (event.type) {
    case "TICKET_UPDATED":
    case "TICKET_CREATED":
    case "TICKET_ASSIGNED":
    case "SLA_UPDATED":
      if (event.ticketId) {
        queryClient.invalidateQueries({ queryKey: ["ticket", event.ticketId] });
        queryClient.invalidateQueries({ queryKey: ["tickets"] });
        queryClient.invalidateQueries({ queryKey: ["ticket-messages", event.ticketId] });
        queryClient.invalidateQueries({ queryKey: ["ticket-sla", event.ticketId] });
      }
      break;
    case "MESSAGE_CREATED":
      if (event.ticketId) {
        queryClient.invalidateQueries({ queryKey: ["ticket-messages", event.ticketId] });
      }
      break;
    case "NOTIFICATION_CREATED":
      queryClient.invalidateQueries({ queryKey: ["notifications"] });
      break;
    default:
      queryClient.invalidateQueries({ queryKey: ["tickets"] });
  }
}

class WebSocketClient {
  private ws: WebSocket | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private queryClient: QueryClient | null = null;
  private listeners = new Set<(state: WsConnectionState) => void>();
  private state: WsConnectionState = "disconnected";
  private shouldConnect = false;

  setQueryClient(qc: QueryClient) {
    this.queryClient = qc;
  }

  subscribe(listener: (state: WsConnectionState) => void) {
    this.listeners.add(listener);
    listener(this.state);
    return () => this.listeners.delete(listener);
  }

  private setState(state: WsConnectionState) {
    this.state = state;
    this.listeners.forEach((l) => l(state));
  }

  connect() {
    this.shouldConnect = true;
    if (this.ws?.readyState === WebSocket.OPEN) return;

    const token = tokenGetter();
    if (!token) return;

    this.setState("connecting");
    const url = `${WS_URL}?token=${encodeURIComponent(token)}`;

    try {
      this.ws = new WebSocket(url);

      this.ws.onopen = () => {
        this.setState("connected");
      };

      this.ws.onmessage = (msg) => {
        try {
          const event = JSON.parse(msg.data as string) as WsEvent;
          if (this.queryClient) {
            handleEvent(this.queryClient, event);
          }
        } catch {
          /* ignore malformed */
        }
      };

      this.ws.onclose = () => {
        this.setState("disconnected");
        this.ws = null;
        if (this.shouldConnect) {
          this.reconnectTimer = setTimeout(() => this.connect(), 3000);
        }
      };

      this.ws.onerror = () => {
        this.ws?.close();
      };
    } catch {
      this.setState("disconnected");
    }
  }

  disconnect() {
    this.shouldConnect = false;
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
    this.ws?.close();
    this.ws = null;
    this.setState("disconnected");
  }
}

export const wsClient = new WebSocketClient();

export function useWebSocket(token: string | null) {
  const queryClient = useQueryClient();
  const [connectionState, setConnectionState] =
    useState<WsConnectionState>("disconnected");

  useEffect(() => {
    wsClient.setQueryClient(queryClient);
  }, [queryClient]);

  useEffect(() => {
    configureWsAuth(() => token);
    const unsub = wsClient.subscribe(setConnectionState);

    if (token) {
      wsClient.connect();
    } else {
      wsClient.disconnect();
    }

    return () => {
      unsub();
      wsClient.disconnect();
    };
  }, [token]);

  return connectionState;
}
