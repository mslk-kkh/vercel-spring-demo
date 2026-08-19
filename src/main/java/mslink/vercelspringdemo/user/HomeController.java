package mslink.vercelspringdemo.user;

import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class HomeController {

    private static final Logger log = LoggerFactory.getLogger(HomeController.class);

    private final UserRepository users;

    HomeController(UserRepository users) {
        this.users = users;
    }

    @GetMapping("/")
    public String index(Model model) {
        if (!users.isDatabaseConfigured()) {
            model.addAttribute("status", "not-configured");
            return "index";
        }
        try {
            model.addAttribute("status", "ok");
            model.addAttribute("users", users.findAll());
            model.addAttribute("serverVersion", shortVersion(users.serverVersion()));
        } catch (RuntimeException e) {
            // A misconfigured or unreachable database should explain itself on the page rather
            // than turn into an opaque 500 in the Vercel logs.
            log.error("Failed to read users", e);
            model.addAttribute("status", "error");
            model.addAttribute("error", e.getMessage());
        }
        return "index";
    }

    @GetMapping("/api/users")
    @ResponseBody
    public List<User> apiUsers() {
        return users.findAll();
    }

    @GetMapping("/api/health")
    @ResponseBody
    public Map<String, Object> health() {
        return Map.of("status", "up", "databaseConfigured", users.isDatabaseConfigured());
    }

    /** {@code select version()} returns a long banner; the first three words are enough. */
    private static String shortVersion(String version) {
        if (version == null) {
            return null;
        }
        String[] parts = version.split(" ");
        return parts.length < 2 ? version : parts[0] + " " + parts[1];
    }
}
