package in.maitraautomobiles.store.social;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/settings/links")
class AdminSocialController {
    record Links(@NotNull @Size(max = 20, message = "You can add up to 20 pages.") List<@Valid SocialLink> links) {}

    private final SocialLinks links;

    AdminSocialController(SocialLinks links) {
        this.links = links;
    }

    /** Saves the whole list of pages. */
    @PutMapping
    List<SocialLink> replace(@Valid @RequestBody Links in) {
        links.replace(in.links());
        return links.all();
    }
}
