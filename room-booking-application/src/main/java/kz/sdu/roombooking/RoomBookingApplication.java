package kz.sdu.roombooking;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.SpringApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableCaching      // lets @Cacheable("rooms") in UniversityClient work
@EnableScheduling   // lets the @Scheduled slot refresh in RoomSlotGenerationService run
public class RoomBookingApplication {
    public static void main(String[] args) {
        SpringApplication.run(RoomBookingApplication.class, args);
    }
}
