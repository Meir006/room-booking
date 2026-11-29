package kz.sdu.roombooking.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UnauthenticatedException.class)
    public String handleUnauthenticated() {
        return "redirect:/";
    }

    @ExceptionHandler(ActiveRequestExistsException.class)
    public String handleActiveRequest(ActiveRequestExistsException ex) {
        return "redirect:/booking/" + ex.getRequestId();
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(ResourceNotFoundException ex, Model model) {
        model.addAttribute("message", ex.getMessage());
        return "redirect:/"; // 404 page later
    } 

    @ExceptionHandler(ContributionClosedException.class)
    public String handleContributionClosed(ContributionClosedException ex, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("error", ex.getMessage());
        return "redirect:/contribution/" + ex.getContributionId();
    }

    @ExceptionHandler(ContributionNotAllowedException.class)
    public String handleContributionNotAllowed(ContributionNotAllowedException ex, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("error", ex.getMessage());
        return "redirect:/booking/" + ex.getBookingRequestId();
    }

    @ExceptionHandler(ConflictException.class)
    public String handleConflict(ConflictException ex, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("error", ex.getMessage());
        return "redirect:/booking";
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, DataIntegrityViolationException.class})
    public String handleConcurrentChange(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("error", "The data was changed by someone else. Please try again.");
        return "redirect:/";
    }

    @ExceptionHandler(ActiveContributionExistsException.class)
    public String handleActiveContribution(ActiveContributionExistsException ex) {
        return "redirect:/contribution/" + ex.getContributionId();
    }

}