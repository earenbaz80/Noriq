#!/usr/bin/env python3
"""Servidor local de desarrollo para la página del mapa (app/src/main/assets/map).

Uso:
    python tools/map_dev_server.py [--port 8765]

Abre http://127.0.0.1:8765/ en el navegador. Al guardar cambios en
app/src/main/assets/map/ la página se recarga sola (EventSource).
"""
import argparse
import hashlib
import queue
import threading
import time
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAP_DIR = ROOT / "app" / "src" / "main" / "assets" / "map"

LIVE_RELOAD = b"""<script>
(function () {
  var source = new EventSource('/__dev/events');
  source.onmessage = function (event) {
    if (event.data === 'reload') window.location.reload();
  };
})();
</script>
"""

_clients = []
_clients_lock = threading.Lock()


def fingerprint():
    parts = []
    for path in sorted(MAP_DIR.rglob("*")):
        if path.is_file():
            stat = path.stat()
            parts.append(f"{path.relative_to(MAP_DIR).as_posix()}:{stat.st_mtime_ns}:{stat.st_size}")
    return hashlib.sha1("\n".join(parts).encode()).hexdigest()[:16]


def watch_files(stop_event):
    last = fingerprint()
    while not stop_event.wait(0.5):
        current = fingerprint()
        if current != last:
            last = current
            with _clients_lock:
                for client in _clients:
                    client.put("reload")


class MapDevHandler(SimpleHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def handle(self):
        try:
            super().handle()
        except (ConnectionAbortedError, ConnectionResetError, BrokenPipeError):
            pass

    def do_GET(self):
        path = self.path.split("?", 1)[0]
        if path == "/__dev/stamp":
            self._send_bytes(fingerprint().encode(), "text/plain; charset=utf-8")
            return
        if path == "/__dev/events":
            self._serve_events()
            return
        if path in ("/", "/index.html"):
            html = (MAP_DIR / "index.html").read_bytes()
            if b"</body>" in html:
                html = html.replace(b"</body>", LIVE_RELOAD + b"</body>", 1)
            else:
                html += LIVE_RELOAD
            self._send_bytes(html, "text/html; charset=utf-8")
            return
        super().do_GET()

    def _serve_events(self):
        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream")
        self.send_header("Connection", "keep-alive")
        self.end_headers()
        client = queue.Queue()
        with _clients_lock:
            _clients.append(client)
        try:
            self.wfile.write(b": conectado\n\n")
            self.wfile.flush()
            while True:
                try:
                    message = client.get(timeout=10)
                    self.wfile.write(f"data: {message}\n\n".encode())
                except queue.Empty:
                    self.wfile.write(b": ping\n\n")
                self.wfile.flush()
        except (BrokenPipeError, ConnectionResetError, ConnectionAbortedError, OSError):
            pass
        finally:
            with _clients_lock:
                if client in _clients:
                    _clients.remove(client)
            self.close_connection = True

    def _send_bytes(self, body, content_type):
        self.send_response(200)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()

    def log_message(self, fmt, *args):
        if args and ("/__dev/events" in str(args[0]) or "/__dev/stamp" in str(args[0])):
            return
        super().log_message(fmt, *args)


def main():
    parser = argparse.ArgumentParser(description="Servidor en vivo de la página del mapa de NvGps")
    parser.add_argument("--port", type=int, default=8765, help="puerto local (por defecto 8765)")
    args = parser.parse_args()

    index = MAP_DIR / "index.html"
    if not index.is_file():
        raise SystemExit(f"No se encontró {index}")

    handler = partial(MapDevHandler, directory=str(MAP_DIR))
    server = ThreadingHTTPServer(("127.0.0.1", args.port), handler)
    stop_event = threading.Event()
    threading.Thread(target=watch_files, args=(stop_event,), daemon=True).start()
    print(f"Mapa en vivo en http://127.0.0.1:{args.port}/ (Ctrl+C para salir)", flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        stop_event.set()
        server.server_close()


if __name__ == "__main__":
    main()
