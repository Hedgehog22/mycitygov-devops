package gr.hua.dit.mycitygov.web.ui;

import gr.hua.dit.mycitygov.core.exception.BusinessException;
import gr.hua.dit.mycitygov.core.port.GovIdentityPort;
import gr.hua.dit.mycitygov.core.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import gr.hua.dit.mycitygov.core.service.model.UserRegistrationDto;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class RegistrationController {

    private static final Logger LOGGER = LoggerFactory.getLogger(RegistrationController.class);

    private final UserService userService;
    private final GovIdentityPort govIdentityPort;

    public RegistrationController(UserService userService, GovIdentityPort govIdentityPort) {
        this.userService = userService;
        this.govIdentityPort = govIdentityPort;
    }

    @GetMapping("/register")
    public String showRegistrationForm(
            @RequestParam(required = false) String govToken,
            Model model,
            RedirectAttributes redirectAttributes
    ) {

        if (govToken != null && !govToken.isEmpty()) {
            try {
                var citizen = govIdentityPort.getCitizenIdentity(govToken)
                        .orElseThrow(() -> new BusinessException("Identity token expired or invalid"));

                UserRegistrationDto form = new UserRegistrationDto();
                form.setGovToken(govToken);
                form.setFirstName(citizen.firstName());
                form.setLastName(citizen.lastName());
                form.setAfm(citizen.afm());
                form.setAmka(citizen.amka());

                model.addAttribute("user", form);
                return "register";

            } catch (BusinessException e) {
                redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
                return "redirect:/login";
            } catch (Exception e) {
                LOGGER.error("Failed to verify identity token", e);
                redirectAttributes.addFlashAttribute("errorMessage", "Something went wrong. Please try again later.");
                return "redirect:/login";
            }
        }

        if (!govIdentityPort.isServiceAvailable()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Registration is currently unavailable due to maintenance. Please try again later.");
            return "redirect:/login";
        }

        return "redirect:http://localhost:8081/auth/login";
    }


    @PostMapping("/register")
    public String handleFormSubmission(
            @Valid @ModelAttribute("user") UserRegistrationDto userDto,
            BindingResult bindingResult,
            Model model
    ) {
        if (bindingResult.hasErrors()) {
            LOGGER.debug("Registration form validation failed: {}", bindingResult.getAllErrors());
            return "register";
        }

        try {
            userService.registerCitizen(userDto);
        } catch (BusinessException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return "register";
        } catch (RuntimeException e) {
            LOGGER.error("Failed to register citizen", e);
            model.addAttribute("errorMessage", "Something went wrong. Please try again later.");
            return "register";
        }

        return "redirect:/login?success";
    }

}
