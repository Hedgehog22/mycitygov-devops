package gr.hua.dit.mycitygov.web.ui;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.http.HttpStatus;


@ControllerAdvice
public class GlobalErrorHandlerControllerAdvice {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalErrorHandlerControllerAdvice.class);

    @ExceptionHandler(Exception.class)
    public String handleAnyError(final Exception exception,
                                final HttpServletRequest httpServletRequest,
                                final HttpServletResponse httpServletResponse,
                                final Model model) {
        model.addAttribute("path", httpServletRequest.getRequestURI());

        if (exception instanceof NoResourceFoundException) {
            httpServletResponse.setStatus(HttpStatus.NOT_FOUND.value());
            return "error/404";
        }

        if (exception instanceof ResponseStatusException rse) {
            int status = rse.getStatusCode().value();
            httpServletResponse.setStatus(status);
            if (status == HttpStatus.NOT_FOUND.value()) {
                return "error/404";
            }
            model.addAttribute("message", "You don't have access to this page.");
            return "error/error";
        }

        if (exception instanceof SecurityException) {
            httpServletResponse.setStatus(HttpStatus.FORBIDDEN.value());
            model.addAttribute("message", "You don't have access to this page.");
            return "error/error";
        }

        LOGGER.error("Unhandled exception at {}", httpServletRequest.getRequestURI(), exception);
        httpServletResponse.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
        model.addAttribute("message", "Something went wrong. Please try again later.");
        return "error/error";
    }
}
