#!/usr/bin/env python3
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        if self.path != '/v1/messages':
            self.send_error(404); return
        try:
            size = int(self.headers.get('Content-Length', '0'))
            if not 0 < size <= 512 * 1024:
                self.send_error(413); return
            item = json.loads(self.rfile.read(size).decode('utf-8'))
            assert isinstance(item['id'], str) and isinstance(item['text'], str)
            assert item['type'] in ('test', 'transaction_sms')
            assert isinstance(item['timestamp_ms'], int) and isinstance(item['sender'], str)
        except (ValueError, KeyError, TypeError, AssertionError):
            self.send_error(400); return
        print(f"Received {item['type']} {item['id']}", flush=True)
        data = b'{"ok":true}'
        self.send_response(200)
        self.send_header('Content-Type', 'application/json')
        self.send_header('Content-Length', str(len(data)))
        self.end_headers(); self.wfile.write(data)

if __name__ == '__main__':
    ThreadingHTTPServer(('0.0.0.0', 8000), Handler).serve_forever()
