# Advanced relay — lab-only transport

This process binds to loopback and requires a separately configured HTTPS reverse
proxy. It is an ephemeral mailbox; it does not authenticate parental signatures.
The child must still verify each signature against its enrolled keys, the exact
pending challenge, and the two-minute expiry. Do not expose this service directly
to the public Internet.

The relay permits up to 16 concurrent connections, applies a four-second socket
inactivity timeout before parsing HTTP headers, and serializes mailbox updates
after a complete request body is received. Requests over the worker limit are
disconnected; clients should retry. An incomplete connection no longer blocks
all other families. These controls are not comprehensive denial-of-service
protection: the proxy needs limits on request/header duration, request sizes,
concurrent connections and rate, and must avoid logging authorization headers.
The existing 512-channel limit can still be exhausted by abusive clients.

Verify locally with `python3 -m unittest discover -s relay -v`. The regression
suite exercises concurrent families, incomplete headers and bodies, channel
isolation, request replacement, and challenge expiry. It does not validate
end-to-end Android operation, live HTTPS deployment, or real-world emergency
calling. Offline QR authorization remains the recovery path if the relay is down.
