package in.eb.identity;

import in.eb.ApiProblem;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
class LocalInbox implements OtpDelivery {
    private record Message(String code, Instant expiresAt) {}
    private final ConcurrentHashMap<UUID, Message> messages = new ConcurrentHashMap<>();

    @Override
    public void send(UUID challengeId, String destination, String code, Instant expiresAt) {
        if (!destination.matches("\\+120255501[0-9]{2}")) throw ApiProblem.invalid("phone");
        messages.put(challengeId, new Message(code, expiresAt));
    }

    String read(UUID id) {
        Message message = messages.remove(id);
        if (message == null || !message.expiresAt.isAfter(Instant.now())) throw new ApiProblem(404, "UNAVAILABLE");
        return message.code;
    }

    @Scheduled(fixedDelay = 60000)
    void discardExpired() {
        messages.values().removeIf(message -> !message.expiresAt.isAfter(Instant.now()));
    }
}
