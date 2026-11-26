/**
 * Entry point for clients (ADR 0014): routes requests to the services by path prefix and limits how often one player
 * may try to book.
 *
 * <p>The gateway has no domain and no use cases, so it is no hexagon: {@code routing} forwards requests (Vert.x HTTP
 * Proxy), {@code ratelimit} keeps one token bucket per player in Redis (Bucket4j), {@code config} holds both settings.
 */
package io.github.caidue.deuce.gateway;
