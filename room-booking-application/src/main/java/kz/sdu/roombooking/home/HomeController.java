package kz.sdu.roombooking.home;

import kz.sdu.roombooking.university.UniversityClient;
import kz.sdu.roombooking.university.dto.UniLoginResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;


@Controller
@RequiredArgsConstructor
public class HomeController {

    private final UniversityClient universityClient;

    @GetMapping("/")
    public String home(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");

        model.addAttribute("loggedIn", userId != null);
        model.addAttribute("userId", userId);

        return "home";
    }

    @PostMapping("/login")
    public String login(@RequestParam String userId,
                        @RequestParam String password,
                        HttpSession session,
                        RedirectAttributes redirectAttributes) {
        try {
            UniLoginResponse response = universityClient.login(userId, password);
            if (response == null || !response.authenticated()) {
                redirectAttributes.addFlashAttribute("error", "Invalid student ID or password");
                return "redirect:/";
            }
            session.setAttribute("userId", Long.valueOf(response.studentId()));
            session.setAttribute("fullName", response.fullName());
        } catch (HttpClientErrorException.Unauthorized e) {
            redirectAttributes.addFlashAttribute("error", "Invalid student ID or password");
        } catch (NumberFormatException e) {
            redirectAttributes.addFlashAttribute("error", "Student ID must be numeric");
        } catch (RestClientException e) {
            redirectAttributes.addFlashAttribute("error", "University service is unavailable");
        }
        return "redirect:/";
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }
}