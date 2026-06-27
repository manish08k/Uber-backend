package com.uber.notification.handler;

import com.uber.common.events.NotificationEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.Base64;

@Slf4j
@Component
public class SmsNotificationHandler {

    @Value("${twilio.account.sid:AC_placeholder}")
    private String accountSid;

    @Value("${twilio.auth.token:token_placeholder}")
    private String authToken;

    @Value("${twilio.from.number:+1234567890}")
    private String fromNumber;

    private final RestTemplate restTemplate = new RestTemplate();

    public void send(NotificationEvent event) {
        String toNumber = resolvePhoneNumber(event.getRecipientId());
        if (toNumber == null) return;

        String url = "https://api.twilio.com/2010-04-01/Accounts/" + accountSid + "/Messages.json";

        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("From", fromNumber);
        params.add("To", toNumber);
        params.add("Body", event.getTitle() + ": " + event.getBody());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.set("Authorization", "Basic " + Base64.getEncoder()
            .encodeToString((accountSid + ":" + authToken).getBytes()));

        try {
            restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(params, headers), String.class);
            log.debug("SMS sent to {}", toNumber);
        } catch (Exception e) {
            log.error("SMS failed for {}: {}", event.getRecipientId(), e.getMessage());
            throw e;
        }
    }

    private String resolvePhoneNumber(String userId) {
        return null;
    }
}
