package team.sprintory_backend.slack.services;


import org.junit.jupiter.api.Test;
import team.sprintory_backend.slack.models.SlackRetryPolicy;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class SlackMessagesTest {
    @Test void formatsOnlyTheAllowedFieldsAndDoesNotExpandMentions(){
        String message=SlackMessages.task("Mobile & App","MOB-42","<!channel> <https://example.com|click> a@example.org", "was moved to Done", "Sara");
        assertTrue(message.contains("<!channel>"));
        assertFalse(message.contains("a@example.org"));
        var payload=SlackMessages.payload(message,"https://sprintory.example/workspaces/1/projects/2/tasks/42");
        assertEquals(false,payload.get("mrkdwn"));
        assertEquals(false,payload.get("unfurl_links"));
        assertEquals(false,payload.get("unfurl_media"));
        assertTrue(payload.get("text").toString().contains("&lt;!channel&gt;"));
        var first=(Map<?,?>)((List<?>)payload.get("blocks")).get(0);
        assertEquals("plain_text",((Map<?,?>)first.get("text")).get("type"));
        assertEquals(message,((Map<?,?>)first.get("text")).get("text"));
        assertFalse(SlackMessages.safe("https://hooks.slack.com/services/T1/B1/secretABC").contains("secretABC"));
    }
    @Test void encryptsWithFreshNonceAndAuthenticatesIdentity(){
        SlackCrypto c=new SlackCrypto(Base64.getEncoder().encodeToString(new byte[32]));
        String secret="https://hooks.slack.com/services/T1/B1/example";
        String a=c.encrypt(secret,"1:T1:C1"), b=c.encrypt(secret,"1:T1:C1");
        assertNotEquals(a,b);assertFalse(a.contains(secret));assertEquals(secret,c.decrypt(a,"1:T1:C1"));
        assertThrows(IllegalStateException.class,()->c.decrypt(a,"2:T1:C1"));
        byte[] bytes=Base64.getDecoder().decode(a);bytes[bytes.length-1]^=1;
        assertThrows(IllegalStateException.class,()->c.decrypt(Base64.getEncoder().encodeToString(bytes),"1:T1:C1"));
        assertFalse(new SlackCrypto("not a key").configured());
        assertNotEquals(SlackCrypto.state(),SlackCrypto.state());assertEquals(64,SlackCrypto.hash("state").length());
    }
    @Test void validatesProviderHostsAndClassifiesFailuresWithoutRawBody(){
        assertTrue(SlackClient.validWebhook("https://hooks.slack.com/services/T1/B1/secret"));
        for(String url:List.of("http://hooks.slack.com/services/T1/B1/secret","https://hooks.slack.com.evil.example/services/T1/B1/secret","https://hooks.slack.com@evil.example/services/T1/B1/secret","https://hooks.slack.com:444/services/T1/B1/secret","https://hooks.slack.com/services/T1/B1/secret?x=1"))assertFalse(SlackClient.validWebhook(url));
        assertTrue(SlackClient.validConfiguration("https://example.slack.com/services/B123"));
        assertFalse(SlackClient.validConfiguration("https://hooks.slack.com/services/T1/B1/secret"));
        assertFalse(SlackClient.validRedirect("http://localhost:5173/integrations/slack/callback"));
        assertEquals(SlackClient.Outcome.SENT,SlackClient.classify(200,"ok","").outcome());
        assertEquals(SlackClient.Outcome.BROKEN,SlackClient.classify(403,"action_prohibited","").outcome());
        assertEquals(SlackClient.Outcome.BROKEN,SlackClient.classify(404,"no_service","").outcome());
        assertEquals(SlackClient.Outcome.RETRY,SlackClient.classify(503,"unexpected secret","").outcome());
        assertEquals("message_rejected",SlackClient.classify(400,"unexpected secret","").error());
        assertEquals(120,SlackClient.classify(429,"rate_limited","120").retryAfter());
        assertEquals(1,SlackClient.classify(429,"rate_limited","invalid").retryAfter());
        assertEquals(List.of(60L,300L,900L,3600L,21600L),java.util.stream.IntStream.rangeClosed(1,5).mapToObj(SlackRetryPolicy::retryDelay).toList());
    }
}
