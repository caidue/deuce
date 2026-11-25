/**
 * Simulated payment provider: charges, split payments and refunds.
 *
 * <p>Hexagonal layout: {@code domain}, {@code application.command}, {@code application.query},
 * {@code adapter.in}, {@code adapter.out}. See docs/adr/0006 and 0007.
 */
package io.github.caidue.deuce.payment;
