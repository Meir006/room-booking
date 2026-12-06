package kz.sdu.roombooking.university;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import kz.sdu.roombooking.university.service.RoomSlotGenerationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// the university service calls this when its timetable or rooms change
@Slf4j
@RestController
@RequestMapping("/internal/university")
public class UniversityEventController {

    private final RoomSlotGenerationService slotGenerationService;
    private final byte[] secret;

    public UniversityEventController(RoomSlotGenerationService slotGenerationService,
                                     @Value("${uni.webhook-secret}") String secret) {
        this.slotGenerationService = slotGenerationService;
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/events")
    public ResponseEntity<Void> onUniversityEvent(
            @RequestHeader(value = "X-Uni-Secret", required = false) String providedSecret) {

        if (providedSecret == null
                || !MessageDigest.isEqual(providedSecret.getBytes(StandardCharsets.UTF_8), secret)) {
            log.warn("University event rejected: wrong or missing secret");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        slotGenerationService.requestRefresh();
        return ResponseEntity.accepted().build();
    }
}
