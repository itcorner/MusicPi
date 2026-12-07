"""HTTPS in front of the test web server, like Caddy on the Pi: the same certificates and the same /ca/ download."""

import socket
import ssl
import sys
import threading
from pathlib import Path

CA_PATH = b"/ca/mpdrussoundpi-ca.crt"


def pump(source, target):
    try:
        while data := source.recv(65536):
            target.sendall(data)
    except OSError:
        pass
    finally:
        for end in (source, target):
            try:
                end.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass


def serve(raw, context, ca):
    try:
        with context.wrap_socket(raw, server_side=True) as client:
            head = client.recv(65536)
            if head.startswith(b"GET " + CA_PATH + b" "):
                client.sendall(b"HTTP/1.1 200 OK\r\nContent-Type: application/x-x509-ca-cert\r\nConnection: close\r\n"
                               b"Content-Length: %d\r\n\r\n" % len(ca) + ca)
                return
            if not head:
                return
            with socket.create_connection(("127.0.0.1", 8000)) as server:
                server.sendall(head)
                threading.Thread(target=pump, args=(server, client), daemon=True).start()
                pump(client, server)
    except OSError:
        pass  # Refused certificates and closed connections are normal here.


def main():
    host, port, directory = sys.argv[1], int(sys.argv[2]), Path(sys.argv[3])
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    context.load_cert_chain(directory / "server.crt", directory / "server.key")
    ca = (directory / "public/mpdrussoundpi-ca.crt").read_bytes()
    with socket.create_server((host, port)) as listener:
        while True:
            raw, _ = listener.accept()
            threading.Thread(target=serve, args=(raw, context, ca), daemon=True).start()


if __name__ == "__main__":
    main()
