package com.tushargupta.paypulse;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WalletAndLedgerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullEndToEndWalletTopUpIdempotencyTransferAndLedgerStatement() throws Exception {
        // 1. Register user (auto-provisions INR wallet)
        String registerBody = """
                {
                  "fullName": "Tushar Gupta",
                  "email": "tushar.e2e@example.com",
                  "phone": "+919335810099",
                  "password": "Password123"
                }
                """;
        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        String token = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("token").asText();

        // 2. Create a second USD wallet
        mockMvc.perform(post("/api/wallets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currency\":\"USD\"}"))
                .andExpect(status().isCreated());

        // 3. List wallets to obtain wallet numbers
        MvcResult walletsRes = mockMvc.perform(get("/api/wallets")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode wallets = objectMapper.readTree(walletsRes.getResponse().getContentAsString());
        assertThat(wallets.size()).isEqualTo(2);

        String inrWallet = null;
        String usdWallet = null;
        for (JsonNode w : wallets) {
            if ("INR".equals(w.get("currency").asText())) {
                inrWallet = w.get("walletNumber").asText();
            } else if ("USD".equals(w.get("currency").asText())) {
                usdWallet = w.get("walletNumber").asText();
            }
        }
        assertThat(inrWallet).isNotNull();
        assertThat(usdWallet).isNotNull();

        // 4. Top up INR wallet and verify idempotency on duplicate request
        String topUpJson = """
                {
                  "walletNumber": "%s",
                  "amount": 1000.00,
                  "idempotencyKey": "e2e-topup-1",
                  "description": "Initial deposit"
                }
                """.formatted(inrWallet);

        MvcResult firstTopUp = mockMvc.perform(post("/api/transactions/topup")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(topUpJson))
                .andExpect(status().isCreated())
                .andReturn();

        MvcResult duplicateTopUp = mockMvc.perform(post("/api/transactions/topup")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(topUpJson))
                .andExpect(status().isCreated())
                .andReturn();

        String ref1 = objectMapper.readTree(firstTopUp.getResponse().getContentAsString()).get("referenceId").asText();
        String ref2 = objectMapper.readTree(duplicateTopUp.getResponse().getContentAsString()).get("referenceId").asText();
        assertThat(ref1).isEqualTo(ref2);

        // 5. Transfer INR -> USD across wallets
        String transferJson = """
                {
                  "sourceWalletNumber": "%s",
                  "targetWalletNumber": "%s",
                  "amount": 200.00,
                  "idempotencyKey": "e2e-xfer-1",
                  "description": "FX transfer"
                }
                """.formatted(inrWallet, usdWallet);

        mockMvc.perform(post("/api/transactions/transfer")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        // 6. Verify double-entry statement & SQL analytics
        mockMvc.perform(get("/api/wallets/" + inrWallet + "/statement")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/transactions/analytics")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOutgoing").value(200.0));
    }
}
