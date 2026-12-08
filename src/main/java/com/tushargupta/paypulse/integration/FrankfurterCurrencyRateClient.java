package com.tushargupta.paypulse.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * Third-party FX API adapter using Frankfurter (api.frankfurter.app) with resilient fallback rates.
 */
@Component
public class FrankfurterCurrencyRateClient implements CurrencyRateClient {

    private static final Logger log = LoggerFactory.getLogger(FrankfurterCurrencyRateClient.class);

    // Fallback reference rates relative to 1 USD when external API is unreachable
    private static final Map<String, BigDecimal> USD_BASE_RATES = Map.of(
            "USD", BigDecimal.ONE,
            "INR", new BigDecimal("84.500000"),
            "EUR", new BigDecimal("0.920000"),
            "GBP", new BigDecimal("0.790000")
    );

    private final RestClient restClient;

    public FrankfurterCurrencyRateClient(
            @Value("${app.fx.base-url}") String baseUrl,
            @Value("${app.fx.timeout-ms:3000}") int timeoutMs) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeoutMs);
        requestFactory.setReadTimeout(timeoutMs);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public FxQuote getExchangeRate(String fromCurrency, String toCurrency) {
        String from = fromCurrency.toUpperCase();
        String to = toCurrency.toUpperCase();

        if (from.equals(to)) {
            return new FxQuote(from, to, BigDecimal.ONE.setScale(6, RoundingMode.HALF_UP), "IDENTITY");
        }

        try {
            FrankfurterResponse response = restClient.get()
                    .uri("/latest?from={from}&to={to}", from, to)
                    .retrieve()
                    .body(FrankfurterResponse.class);

            if (response != null && response.rates() != null && response.rates().containsKey(to)) {
                BigDecimal liveRate = response.rates().get(to).setScale(6, RoundingMode.HALF_UP);
                return new FxQuote(from, to, liveRate, "FRANKFURTER_LIVE");
            }
        } catch (Exception ex) {
            log.warn("FX API unavailable ({} -> {}), using fallback rate: {}", from, to, ex.getMessage());
        }

        return new FxQuote(from, to, computeFallbackRate(from, to), "FALLBACK_REFERENCE");
    }

    BigDecimal computeFallbackRate(String from, String to) {
        BigDecimal fromPerUsd = USD_BASE_RATES.getOrDefault(from, BigDecimal.ONE);
        BigDecimal toPerUsd = USD_BASE_RATES.getOrDefault(to, BigDecimal.ONE);
        return toPerUsd.divide(fromPerUsd, 6, RoundingMode.HALF_UP);
    }

    public record FrankfurterResponse(String base, Map<String, BigDecimal> rates) {}
}
