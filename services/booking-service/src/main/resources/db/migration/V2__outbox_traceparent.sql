-- W3C trace context (00-<trace id>-<span id>-<flags>), relayed as the Kafka header traceparent.
ALTER TABLE outbox_event ADD COLUMN traceparent varchar(55);
