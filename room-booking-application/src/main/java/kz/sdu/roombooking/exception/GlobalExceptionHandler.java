package kz.sdu.roombooking.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UnauthenticatedException.class)
    public String handleUnauthenticated() {
        log.warn("Unauthenticated access attempted");
        return "redirect:/";
    }

    @ExceptionHandler(ActiveRequestExistsException.class)
    public String handleActiveRequest(ActiveRequestExistsException ex) {
        log.warn("Booking rejected: user has already active request {}", ex.getRequestId());
        return "redirect:/booking/" + ex.getRequestId();
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public String handleNotFound(ResourceNotFoundException ex, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("error", ex.getMessage());
        return "redirect:/";
    }

      @ExceptionHandler(ContributionClosedException.class)
    public String handleContributionClosed(ContributionClosedException ex, RedirectAttributes redirectAttributes) {
        log.warn("Contribution {} is closed: {}", ex.getContributionId(), ex.getMessage());
        redirectAttributes.addFlashAttribute("error", ex.getMessage());
        return "redirect:/contribution/" + ex.getContributionId();
    }

    @ExceptionHandler(ContributionNotAllowedException.class)
    public String handleContributionNotAllowed(ContributionNotAllowedException ex, RedirectAttributes redirectAttributes) {
        log.warn("Contribution not allowed for booking {}: {}", ex.getBookingRequestId(), ex.getMessage());
        redirectAttributes.addFlashAttribute("error", ex.getMessage());
        return "redirect:/booking/" + ex.getBookingRequestId();
    }

    @ExceptionHandler(ConflictException.class)
    public String handleConflict(ConflictException ex, RedirectAttributes redirectAttributes) {
        log.warn("Booking conflict: {}", ex.getMessage());
        redirectAttributes.addFlashAttribute("error", ex.getMessage());
        return "redirect:/booking";
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, DataIntegrityViolationException.class})
    public String handleConcurrentChange(Exception ex, RedirectAttributes redirectAttributes) {
        log.warn("Concurrent change ({}): {}", ex.getClass().getSimpleName(), ex.getMessage());
        redirectAttributes.addFlashAttribute("error", "The data was changed by someone else. Please try again.");
        return "redirect:/";
    }

    @ExceptionHandler(ActiveContributionExistsException.class)
    public String handleActiveContribution(ActiveContributionExistsException ex) {
        log.warn("Active contribution already exists: {}", ex.getContributionId());
        return "redirect:/contribution/" + ex.getContributionId();
    }

    @ExceptionHandler(Exception.class)
    public String handleUnexpected(Exception ex) {
        log.error("Unexpected exception", ex);
        return "redirect:/";
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Void> handleNoResource(NoResourceFoundException ex) {
        log.debug("Static resource not found: {}", ex.getResourcePath());
        return ResponseEntity.notFound().build();
    }
}