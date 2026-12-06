const http = require('http');
const { WebSocketServer, WebSocket } = require('ws');
const server = http.createServer((req,res) => { res.writeHead(200, {'content-type':'text/plain'}); res.end('GalleryBridge relay online\n'); });
const wss = new WebSocketServer({ server, path:'/ws', maxPayload: 128 * 1024 });
const rooms = new Map(); // live connections only; no messages or files are persisted
function validRoom(s) { return typeof s === 'string' && /^[a-f0-9]{64}$/i.test(s); }
wss.on('connection', (ws, req) => {
  const ip = req.socket.remoteAddress || 'unknown';
  ws.on('message', (raw, binary) => {
    let data; try { data = JSON.parse(raw.toString()); } catch { ws.close(1008, 'invalid message'); return; }
    if (!ws.room) {
      if (data.type !== 'join' || !validRoom(data.room)) { ws.close(1008, 'invalid room'); return; }
      ws.room = data.room; let room = rooms.get(ws.room); if (!room) { room = new Set(); rooms.set(ws.room, room); }
      if (room.size >= 2) { ws.close(1013, 'pair is already connected'); return; }
      room.add(ws); ws.send(JSON.stringify({ type:'joined' })); return;
    }
    const room = rooms.get(ws.room); if (!room) return;
    for (const peer of room) if (peer !== ws && peer.readyState === WebSocket.OPEN) peer.send(raw, { binary });
  });
  ws.on('close', () => { if (ws.room) { const r=rooms.get(ws.room); if(r){r.delete(ws); if(!r.size) rooms.delete(ws.room);} } });
  ws.on('error', () => {});
});
server.listen(process.env.PORT || 8080, '0.0.0.0', () => console.log('GalleryBridge relay listening'));
