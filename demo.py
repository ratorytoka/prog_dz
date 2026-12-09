import json
from http.server import BaseHTTPRequestHandler, HTTPServer


class Handler(BaseHTTPRequestHandler):
    received = {}

    def do_PUT(self):
        path = self.path.split("/")
        if len(path) != 3 or path[1] != "critical-reviews":
            self.send_error(404)
            return
        review_id = path[2]
        try:
            data = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
            if not isinstance(data, dict) or data.get("id") != review_id:
                raise ValueError()
        except (KeyError, ValueError, TypeError):
            self.send_error(400)
            return

        # повтор с тем же id хранится один раз
        self.received.setdefault(review_id, True)
        reply = json.dumps({"id": review_id}).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(reply)))
        self.end_headers()
        self.wfile.write(reply)


if __name__ == "__main__":
    HTTPServer(("127.0.0.1", 8081), Handler).serve_forever()
