package com.email_writer;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Service
public class EmailGeneratorService {

   private final WebClient webClient;
   private final String apiKey;

    public EmailGeneratorService( WebClient.Builder webClientBuilder,
            @Value("${gemini.api.url}") String baseUrl, @Value("${gemini.api.key}") String geminiApiKey) {
        this.webClient = webClientBuilder.baseUrl(baseUrl).build();
        this.apiKey = geminiApiKey;
    }

    public String generateEmailReply(EmailRequest emailRequest) {

        String prompt = buildPrompt(emailRequest);

        String requestBody = String.format("""
                {
                    "contents": [
                      {
                        "parts": [
                          {
                            "text": "%s"
                          }
                        ]
                      }
                    ]
                  }
                """,prompt);

        String response = webClient.post()
                .uri(uriBuilder -> uriBuilder
                .path("/v1beta/models/gemini-2.0-flash:generateContent").build())
                .header("X-goog-api-key", apiKey)
                .header("Content-Type", "application/json")
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(String.class)
                .block();


        return extractResponseContent(response);
    }

    private String extractResponseContent(String response) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root =mapper.readTree(response);
            return root.path("candidates")
                    .get(0)
                    .path("content")
                    .path("parts")
                    .get(0)
                    .path("text")
                    .asText();

        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    private String buildPrompt(EmailRequest emailRequest) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("You are an AI assistant tasked with drafting a professional email reply.\n\n");

        if (emailRequest.getTone() != null && !emailRequest.getTone().isEmpty()) {
            prompt.append("Tone: ").append(emailRequest.getTone()).append("\n");
        } else {
            prompt.append("Tone: Professional and polite\n");
        }

        prompt.append("Instructions:\n")
                .append("1. Reply directly to the original email below.\n")
                .append("2. Keep the response concise, clear, and professional.\n")
                .append("3. Maintain proper email etiquette (greeting, body, closing).\n\n")
                .append("4. Do not provide subject.\n\n");


        prompt.append("Original Email:\n")
                .append(emailRequest.getContent())
                .append("\n\n");

        prompt.append("Draft the reply email now:");

        return prompt.toString();
    }

}
