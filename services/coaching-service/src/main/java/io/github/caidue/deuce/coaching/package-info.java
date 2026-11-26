/**
 * Coaches and lessons (ADR 0018): the lesson saga with a pivot and retried payouts, on Temporal.
 *
 * <p>Hexagonal layout: {@code domain}, {@code application.command}, {@code application.query},
 * {@code application.saga}, {@code adapter.in}, {@code adapter.out}. See docs/adr/0006 and 0007.
 */
package io.github.caidue.deuce.coaching;
