package kz.sdu.roombooking.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

// "Now" is always Monday 2026-12-07, 10:00 in Almaty, so the tests do not depend on the real date.
@TestConfiguration
public class FixedClockTestConfig {

    @Bean
    @Primary
    public Clock testClock() {
        return Clock.fixed(Instant.parse("2026-12-07T05:00:00Z"), ZoneId.of("Asia/Almaty"));
    }
}
