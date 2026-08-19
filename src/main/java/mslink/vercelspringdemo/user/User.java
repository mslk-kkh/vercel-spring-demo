package mslink.vercelspringdemo.user;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

public record User(long id, String name, String email, OffsetDateTime createdAt) {

    private static final DateTimeFormatter DISPLAY_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** Formatted here rather than in the template, to avoid depending on Thymeleaf's #temporals. */
    @JsonIgnore
    public String displayCreatedAt() {
        return createdAt == null ? "" : DISPLAY_FORMAT.format(createdAt);
    }
}
