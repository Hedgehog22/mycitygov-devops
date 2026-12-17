package gr.hua.dit.govidentifymock.web.ui;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.view.RedirectView;

@Controller
public class AuthController {


    @GetMapping("/auth/login")
    public String showLoginPage() {
        return "mock-login";
    }

    @PostMapping("/auth/login")
    public RedirectView handleLogin(@RequestParam String username, @RequestParam String password) {
        if ("demo".equals(username) && "demo".equals(password)) {
            return new RedirectView("http://localhost:8080/register?govToken=valid-token-111");
        }
        if ("demo2".equals(username) && "demo2".equals(password)) {
            return new RedirectView("http://localhost:8080/register?govToken=valid-token-222");
        }
        return new RedirectView("/auth/login?error");
    }
}
