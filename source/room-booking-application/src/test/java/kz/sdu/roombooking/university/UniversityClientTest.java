package kz.sdu.roombooking.university;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;

import kz.sdu.roombooking.university.dto.UniLoginResponse;

class UniversityClientTest {

    private MockRestServiceServer server;
    private UniversityClient client;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper()
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

        RestClient.Builder builder = RestClient.builder()
                .messageConverters(c -> {
                    c.clear();
                    c.add(new MappingJackson2HttpMessageConverter(mapper));
                });

        server = MockRestServiceServer.bindTo(builder).build();
        client = new UniversityClient(builder, "http://uni.test");
    }

    @Test
    void getRooms_returnsRoomsFromUniversity() {
        server.expect(requestTo("http://uni.test/api/uni/rooms"))
                .andRespond(withSuccess("[{\"code\":\"B201\",\"block\":\"B\",\"floor\":2}]",
                        MediaType.APPLICATION_JSON));

        var rooms = client.getRooms();

        assertEquals(1, rooms.size());
        assertEquals("B201", rooms.get(0).code());
    }

    @Test
    void login_returnsStudentData() {
        server.expect(requestTo("http://uni.test/api/uni/login"))
                .andRespond(withSuccess(
                        "{\"authenticated\":true,\"student_id\":\"210101001\",\"full_name\":\"Aigerim\"}",
                        MediaType.APPLICATION_JSON));

        UniLoginResponse response = client.login("210101001", "secret");

        assertTrue(response.authenticated());
        assertEquals("210101001", response.studentId());
    }
}