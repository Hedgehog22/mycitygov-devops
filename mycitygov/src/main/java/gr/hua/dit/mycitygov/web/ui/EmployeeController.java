package gr.hua.dit.mycitygov.web.ui;

import gr.hua.dit.mycitygov.core.exception.BusinessException;
import gr.hua.dit.mycitygov.core.model.Attachment;
import gr.hua.dit.mycitygov.core.model.Request;
import gr.hua.dit.mycitygov.core.model.RequestStatus;
import gr.hua.dit.mycitygov.core.model.User;
import gr.hua.dit.mycitygov.core.port.FileStoragePort;
import gr.hua.dit.mycitygov.core.repository.AttachmentRepository;
import gr.hua.dit.mycitygov.core.repository.RequestRepository;
import gr.hua.dit.mycitygov.core.repository.UserRepository;


import gr.hua.dit.mycitygov.core.service.impl.AppointmentService;
import gr.hua.dit.mycitygov.core.service.impl.EmployeeService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


@Controller
@RequestMapping("/employee")
public class EmployeeController {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmployeeController.class);

    private final EmployeeService employeeService;
    private final UserRepository userRepository;
    private final RequestRepository requestRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileStoragePort fileStoragePort;
    private final AppointmentService appointmentService;

    public EmployeeController(EmployeeService employeeService,
                              UserRepository userRepository,
                              RequestRepository requestRepository,
                              AttachmentRepository attachmentRepository,
                              FileStoragePort fileStoragePort, AppointmentService appointmentService) {
        this.employeeService = employeeService;
        this.userRepository = userRepository;
        this.requestRepository = requestRepository;
        this.attachmentRepository = attachmentRepository;
        this.fileStoragePort = fileStoragePort;
        this.appointmentService = appointmentService;
    }


    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        String email = userDetails.getUsername();
        User employee = userRepository.findByEmail(email).orElseThrow();
        model.addAttribute("employee", employee);

        Long deptId = (employee.getDepartment() != null) ? employee.getDepartment().getId() : null;

        if (deptId != null) {
            model.addAttribute("unassignedRequests", employeeService.getUnassignedRequests(deptId));
        } else {
            model.addAttribute("unassignedRequests", java.util.Collections.emptyList());
        }

        model.addAttribute("myRequests", employeeService.getMyRequests(employee.getId()));
        model.addAttribute("appointments", employeeService.getAllAppointments(employee.getId()));

        return "employee/dashboard";
    }


    private void checkDepartmentAccess(Long requestId, UserDetails userDetails) {
    boolean isAdmin = userDetails.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    if (isAdmin) return;

    User employee = userRepository.findByEmail(userDetails.getUsername())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    if (employee.getDepartment() == null
            || !requestRepository.existsByIdAndRequestTypeDepartmentId(
                    requestId, employee.getDepartment().getId())) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}

    @GetMapping("/requests/{requestId}/attachments/{attachmentId}/download")
    public String downloadAttachment(@PathVariable Long requestId, @PathVariable Long attachmentId,
                                    @AuthenticationPrincipal UserDetails userDetails) {
        checkDepartmentAccess(requestId, userDetails);
        Attachment attachment = attachmentRepository.findByIdAndRequestId(attachmentId, requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return "redirect:" + fileStoragePort.getFileUrl(attachment.getStorageKey());
    }

    @GetMapping("/requests/{id}/download-result")
    public String downloadResult(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        checkDepartmentAccess(id, userDetails);
        Request request = requestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (request.getResultDocumentKey() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No result document found");
        }
        return "redirect:" + fileStoragePort.getFileUrl(request.getResultDocumentKey());
    }



    @PostMapping("/requests/{id}/claim")
    public String claimRequest(@PathVariable Long id,
                               @AuthenticationPrincipal UserDetails userDetails,
                               RedirectAttributes redirectAttributes) {
        try {
            employeeService.claimRequest(id, userDetails.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Request assigned to you!");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            LOGGER.error("Failed to claim request {}", id, e);
            redirectAttributes.addFlashAttribute("errorMessage", "Something went wrong. Please try again later.");
        }
        return "redirect:/employee/dashboard";
    }

    @PostMapping("/requests/{id}/process")
    public String processRequest(@PathVariable Long id,
                                 @RequestParam("action") String action,
                                 @RequestParam(value = "comments", required = false) String comments,
                                 @RequestParam(value = "resultFile", required = false) MultipartFile resultFile,
                                 RedirectAttributes redirectAttributes) {
        try {
            RequestStatus newStatus;
            switch (action) {
                case "approve": newStatus = RequestStatus.APPROVED; break;
                case "reject":  newStatus = RequestStatus.REJECTED; break;
                case "info":    newStatus = RequestStatus.PENDING_INFO; break;
                default: throw new IllegalArgumentException("Unknown action");
            }

            employeeService.processRequest(id, newStatus, comments, resultFile);
            redirectAttributes.addFlashAttribute("successMessage", "Request updated to: " + newStatus);
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            LOGGER.error("Failed to process request {} with action {}", id, action, e);
            redirectAttributes.addFlashAttribute("errorMessage", "Something went wrong. Please try again later.");
        }
        return "redirect:/employee/dashboard";
    }

    @PostMapping("/appointments/{id}/cancel")
    public String cancelAppointment(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            appointmentService.cancelAppointmentByEmployee(id);
            redirectAttributes.addFlashAttribute("successMessage", "Appointment cancelled.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            LOGGER.error("Failed to cancel appointment {} by employee", id, e);
            redirectAttributes.addFlashAttribute("errorMessage", "Something went wrong. Please try again later.");
        }
        return "redirect:/employee/dashboard";
    }


    @PostMapping("/appointments/{id}/complete")
    public String completeAppointment(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            appointmentService.completeAppointment(id);
            redirectAttributes.addFlashAttribute("successMessage", "Appointment completed successfully!");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            LOGGER.error("Failed to complete appointment {}", id, e);
            redirectAttributes.addFlashAttribute("errorMessage", "Something went wrong. Please try again later.");
        }
        return "redirect:/employee/dashboard";
    }

}
