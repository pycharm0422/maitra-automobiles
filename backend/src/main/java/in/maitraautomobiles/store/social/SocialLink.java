package in.maitraautomobiles.store.social;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** One of the business's pages elsewhere, such as Facebook or Instagram. */
public record SocialLink(
        @NotBlank(message = "Enter a name for each page.") @Size(max = 40, message = "A page's name can have up to 40 characters.") String name,
        @NotBlank(message = "Enter a link for each page.") @Size(max = 300, message = "A link can have up to 300 characters.") String url) {}
