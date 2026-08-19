package mslink.vercelspringdemo.user;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mslink.vercelspringdemo.config.DatabaseInitializer;
import mslink.vercelspringdemo.config.VercelOidcTokenSource;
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
    private final DatabaseInitializer databaseInitializer;
    private final VercelOidcTokenSource oidcTokenSource;

    HomeController(UserRepository users, DatabaseInitializer databaseInitializer,
            VercelOidcTokenSource oidcTokenSource) {
        this.users = users;
        this.databaseInitializer = databaseInitializer;
        this.oidcTokenSource = oidcTokenSource;
    }

    @GetMapping("/")
    public String index(Model model) {
        if (!users.isDatabaseConfigured()) {
            model.addAttribute("status", "not-configured");
            return "index";
        }
        try {
            databaseInitializer.ensureInitialized();
            model.addAttribute("status", "ok");
            model.addAttribute("users", users.findAll());
            model.addAttribute("serverVersion", shortVersion(users.serverVersion()));
        } catch (RuntimeException e) {
            // A misconfigured or unreachable database should explain itself on the page rather
            // than turn into an opaque 500 in the Vercel logs.
            log.error("Failed to read users", e);
            model.addAttribute("status", "error");
            model.addAttribute("error", describe(e));
        }
        return "index";
    }

    @GetMapping("/api/users")
    @ResponseBody
    public List<User> apiUsers() {
        databaseInitializer.ensureInitialized();
        return users.findAll();
    }

    @GetMapping("/api/health")
    @ResponseBody
    public Map<String, Object> health() {
        Map<String, Object> health = new LinkedHashMap<>();
        health.put("status", "up");
        health.put("databaseConfigured", users.isDatabaseConfigured());
        health.put("oidcTokenAvailable", oidcTokenSource.hasToken());
        return health;
    }

    /**
     * The useful part of an STS or JDBC failure is usually in a nested cause, so the whole chain is
     * flattened into the message shown on the page.
     */
    private static String describe(Throwable error) {
        StringBuilder message = new StringBuilder();
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (!message.isEmpty()) {
                message.append("\n  caused by: ");
            }
            message.append(current.getClass().getSimpleName()).append(": ").append(current.getMessage());
            if (current.getCause() == current) {
                break;
            }
        }
        return message.toString();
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
