package mslink.vercelspringdemo.user;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Maps {@code public.users(user_id int4, username varchar, email varchar, created_at timestamp)}. */
public record User(int userId, String username, String email, LocalDateTime createdAt) {

    private static final DateTimeFormatter DISPLAY_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** Formatted here rather than in the template, to avoid depending on Thymeleaf's #temporals. */
    @JsonIgnore
    public String displayCreatedAt() {
        return createdAt == null ? "" : DISPLAY_FORMAT.format(createdAt);
    }
}
