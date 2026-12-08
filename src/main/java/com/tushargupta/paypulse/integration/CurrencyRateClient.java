package com.tushargupta.paypulse.integration;

import java.math.BigDecimal;

/**
 * Abstraction for third-party foreign exchange rate providers (Dependency Inversion Principle).
 */
public interface CurrencyRateClient {

    record FxQuote(String fromCurrency, String toCurrency, BigDecimal rate, String source) {}

    FxQuote getExchangeRate(String fromCurrency, String toCurrency);
}
