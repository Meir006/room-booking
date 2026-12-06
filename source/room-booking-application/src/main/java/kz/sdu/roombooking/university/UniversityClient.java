package kz.sdu.roombooking.university;

import kz.sdu.roombooking.university.dto.UniLoginResponse;
import kz.sdu.roombooking.university.dto.UniRoom;
import kz.sdu.roombooking.university.dto.UniTakenTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
public class UniversityClient {

    private final RestClient restClient;

    // RestClient.Builder -> snake case used
    public UniversityClient(RestClient.Builder builder, @Value("${uni.base-url}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    // an empty answer is never cached, so a half-started university service cannot block slots for an hour
    @Cacheable(value = "rooms", unless = "#result == null || #result.isEmpty()")
    public List<UniRoom> getRooms() {
        return restClient.get()
                .uri("/api/uni/rooms")
                .retrieve()
                .body(new ParameterizedTypeReference<List<UniRoom>>() {});
    }

    // called when the university says something changed, so the next getRooms() asks the service again
    @CacheEvict(value = "rooms", allEntries = true)
    public void evictRoomsCache() {
    }

    public List<UniTakenTime> getTaken(LocalDate from, LocalDate to) {
        return restClient.get()
                .uri(uri -> uri.path("/api/uni/rooms/taken")
                        .queryParam("from", from)
                        .queryParam("to", to)
                        .build())
                .retrieve()
                .body(new ParameterizedTypeReference<List<UniTakenTime>>() {});
    }

    /** True if the university knows this student ID (used to validate contribution recipients). */
    public boolean studentExists(String studentId) {
        try {
            restClient.get()
                    .uri("/api/uni/students/{id}", studentId)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (HttpClientErrorException.NotFound e) {
            return false;
        }
    }

    public UniLoginResponse login(String studentId, String password) {
        return restClient.post()
                .uri("/api/uni/login")
                .body(Map.of("student_id", studentId, "password", password))
                .retrieve()
                .body(UniLoginResponse.class);
    }
}