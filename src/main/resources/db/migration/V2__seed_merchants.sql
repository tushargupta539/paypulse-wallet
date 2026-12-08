-- V2: Seed sample telecom/fintech merchant endpoints for third-party webhook integration demo

INSERT INTO merchant_webhooks (merchant_code, merchant_name, callback_url, active)
VALUES
    ('TELECOM_PREPAID', 'Comviva Mobile Recharge', 'https://httpbin.org/post', TRUE),
    ('STREAM_ENTERTAIN', 'StreamMax Entertainment', 'https://httpbin.org/post', TRUE);
