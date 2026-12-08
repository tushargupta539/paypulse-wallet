package com.tushargupta.paypulse.integration;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class FrankfurterCurrencyRateClientTest {

    @Test
    void identityCurrencyReturnsOne() {
        FrankfurterCurrencyRateClient client = new FrankfurterCurrencyRateClient("http://localhost:19999", 200);
        CurrencyRateClient.FxQuote quote = client.getExchangeRate("INR", "INR");

        assertThat(quote.rate()).isEqualByComparingTo("1.000000");
        assertThat(quote.source()).isEqualTo("IDENTITY");
    }

    @Test
    void unreachableApiFallsBackToReferenceRates() {
        FrankfurterCurrencyRateClient client = new FrankfurterCurrencyRateClient("http://localhost:19999", 200);
        CurrencyRateClient.FxQuote quote = client.getExchangeRate("USD", "INR");

        assertThat(quote.source()).isEqualTo("FALLBACK_REFERENCE");
        assertThat(quote.rate()).isGreaterThan(BigDecimal.ONE);
    }
}
