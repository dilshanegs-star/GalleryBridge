const ROOM_PATTERN = /^[a-f0-9]{64}$/i;
const MAX_MESSAGE_LENGTH = 128 * 1024;

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname === "/" && request.method === "GET") {
      return new Response("GalleryBridge relay online\\n", {
        headers: { "content-type": "text/plain; charset=utf-8" },
      });
    }

    const match = url.pathname.match(/^\\/ws\\/([a-f0-9]{64})$/i);
    if (!match || request.headers.get("Upgrade")?.toLowerCase() !== "websocket") {
      return new Response("Not found", { status: 404 });
    }

    const room = match[1].toLowerCase();
    const id = env.ROOMS.idFromName(room);
    return env.ROOMS.get(id).fetch(request);
  },
};

export class RelayRoom {
  constructor(ctx) {
    this.ctx = ctx;
  }

  async fetch(request) {
    const room = new URL(request.url).pathname.split("/").pop()?.toLowerCase();
    if (!room || !ROOM_PATTERN.test(room) || request.headers.get("Upgrade")?.toLowerCase() !== "websocket") {
      return new Response("Invalid WebSocket request", { status: 400 });
    }

    const pair = new WebSocketPair();
    const client = pair[0];
    const server = pair[1];
    this.ctx.acceptWebSocket(server);
    server.serializeAttachment({ room, joined: false });
    return new Response(null, { status: 101, webSocket: client });
  }

  webSocketMessage(socket, message) {
    const attachment = socket.deserializeAttachment() || {};
    if (!attachment.joined) {
      if (typeof message !== "string" || message.length > 1024) {
        socket.close(1008, "invalid join");
        return;
      }
      let data;
      try { data = JSON.parse(message); } catch {
        socket.close(1008, "invalid join");
        return;
      }
      if (data.type !== "join" || data.room?.toLowerCase() !== attachment.room) {
        socket.close(1008, "invalid room");
        return;
      }
      const joined = this.ctx.getWebSockets().filter((peer) => peer.deserializeAttachment()?.joined);
      if (joined.length >= 2) {
        socket.close(1013, "pair is already connected");
        return;
      }
      socket.serializeAttachment({ ...attachment, joined: true });
      socket.send(JSON.stringify({ type: "joined" }));
      return;
    }

    if (typeof message !== "string" || message.length > MAX_MESSAGE_LENGTH || !message.startsWith("E:")) {
      socket.close(1008, "invalid encrypted message");
      return;
    }
    for (const peer of this.ctx.getWebSockets()) {
      if (peer !== socket && peer.deserializeAttachment()?.joined) {
        try { peer.send(message); } catch { /* a disconnected peer is removed by the runtime */ }
      }
    }
  }

  webSocketClose(socket) {
    try { socket.close(); } catch { /* already closed */ }
  }

  webSocketError(socket) {
    try { socket.close(1011, "socket error"); } catch { /* already closed */ }
  }
}
