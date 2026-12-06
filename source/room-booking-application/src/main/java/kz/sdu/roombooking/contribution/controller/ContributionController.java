package kz.sdu.roombooking.contribution.controller;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import kz.sdu.roombooking.booking.service.BookingService;
import kz.sdu.roombooking.contribution.model.ContributionRequest;
import kz.sdu.roombooking.contribution.service.ContributionService;

@Controller
@RequestMapping("/contribution")
public class ContributionController {

    private final ContributionService contributionService;

    public ContributionController(ContributionService contributionService) {
        this.contributionService = contributionService;
    }

    @GetMapping
    public String contributionPage(
            HttpSession session,
            @RequestParam(defaultValue = "0") int page,
            Model model) {

        Long userId = (Long) session.getAttribute("userId");


        Page<ContributionRequest> contributions = contributionService.loadContributionPage(userId, page);

        model.addAttribute("contributions", contributions);

        return "contribution";
    }

    @PostMapping("/send")
    public String sendRequest(@RequestParam Long bookingRequestId,
                              @RequestParam Long receiverId,
                              @RequestParam String message,
                              HttpSession session,
                              RedirectAttributes redirectAttributes,
                            @SessionAttribute(name = "userId", required = false) Long userId) {

        contributionService.sendRequest(bookingRequestId, userId, receiverId, message);

        redirectAttributes.addFlashAttribute("success", "Contribution request sent.");

        return "redirect:/booking/" + bookingRequestId;
    }

    @GetMapping("/{contributionId}")
    public String contributionStatus(@PathVariable Long contributionId, Model model, HttpSession session,
                                    @SessionAttribute(name = "userId", required = false) Long userId) {

        ContributionRequest contribution = contributionService.contributionStatus(contributionId, userId);

        model.addAttribute("contribution", contribution);
        model.addAttribute("required", BookingService.REQUIRED_CONTRIBUTIONS);

        return "contribution-status";
    }

    @PostMapping("/{contributionId}/accept")
    public String accept(@PathVariable Long contributionId, HttpSession session,
                        RedirectAttributes redirectAttributes,
                        @SessionAttribute(name = "userId", required = false) Long userId) {

        int declined = contributionService.accept(contributionId, userId);

        String message = declined == 0
                ? "Contribution accepted."
                : "Contribution accepted. " + declined + " other pending request(s) were declined automatically.";
        redirectAttributes.addFlashAttribute("success", message);

        return "redirect:/contribution/" + contributionId;
    }

    @PostMapping("/{contributionId}/decline")
    public String decline(@PathVariable Long contributionId, HttpSession session,
                          RedirectAttributes redirectAttributes,
                        @SessionAttribute(name = "userId", required = false) Long userId) {

        contributionService.decline(contributionId, userId);

        redirectAttributes.addFlashAttribute("success", "Request declined.");

        return "redirect:/contribution";
    }
}