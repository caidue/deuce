# Kafka Connect with Debezium plus the OpenTelemetry Java agent, so the outbox relay shows up in traces
# (ADR 0009). The agent is downloaded from Maven Central at build time and checked against its published SHA-256.
FROM quay.io/debezium/connect:3.7.1.Final

ARG OTEL_AGENT_VERSION=2.34.0
ARG OTEL_AGENT_SHA256=da44154cea128257779c8a782b9651fd7c0c6aa177cd3810f9a867ac8509555d

RUN mkdir -p /kafka/otel-agent \
    && curl -fsSL -o /kafka/otel-agent/opentelemetry-javaagent.jar \
       "https://repo1.maven.org/maven2/io/opentelemetry/javaagent/opentelemetry-javaagent/${OTEL_AGENT_VERSION}/opentelemetry-javaagent-${OTEL_AGENT_VERSION}.jar" \
    && echo "${OTEL_AGENT_SHA256}  /kafka/otel-agent/opentelemetry-javaagent.jar" | sha256sum -c -
