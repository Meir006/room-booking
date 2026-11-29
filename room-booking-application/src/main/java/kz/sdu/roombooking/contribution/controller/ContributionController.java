package kz.sdu.roombooking.contribution.controller;

import jakarta.servlet.http.HttpSession;
import kz.sdu.roombooking.contribution.service.ContributionService;
import kz.sdu.roombooking.exception.UnauthenticatedException;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/contribution")
@RequiredArgsConstructor
public class ContributionController {
    private final ContributionService contributionService;

    @GetMapping
    public String getContributionRequests(HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");

        if (userId == null) {
            throw new UnauthenticatedException();
        }

        return "contribution";
    }

    @PostMapping("/{id}/accept")
    public void acceptContribution(@PathVariable("id") Long contributionId, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) {
            throw new UnauthenticatedException();
        }
        contributionService.accept(contributionId, userId);
    }

    @PostMapping("/{id}/decline")
    public void declineContribution(@PathVariable("id") Long contributionId, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) {
            throw new UnauthenticatedException();
        }
        contributionService.decline(contributionId, userId);
    }
}