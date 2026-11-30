package kz.sdu.roombooking.university;

import kz.sdu.roombooking.university.DTO.UniLoginResponse;
import kz.sdu.roombooking.university.DTO.UniRoom;
import kz.sdu.roombooking.university.DTO.UniTakenTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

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

    @Cacheable("rooms")
    public List<UniRoom> getRooms() {
        return restClient.get()
                .uri("/api/uni/rooms")
                .retrieve()
                .body(new ParameterizedTypeReference<List<UniRoom>>() {});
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

    public UniLoginResponse login(String studentId, String password) {
        return restClient.post()
                .uri("/api/uni/login")
                .body(Map.of("student_id", studentId, "password", password))
                .retrieve()
                .body(UniLoginResponse.class);
    }
}