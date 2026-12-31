package in.maitraautomobiles.store.social;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.StoreSettings;
import java.net.URI;
import java.util.List;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The pages shown on the contact page, in the order that the admin gave them. */
@Service
public class SocialLinks {
    private static final String SETTING = "social-links";

    private final StoreSettings settings;
    private final JsonMapper json;

    SocialLinks(StoreSettings settings, JsonMapper json) {
        this.settings = settings;
        this.json = json;
    }

    /** Reads the list. Empty until an admin adds a page. Calls StoreSettings.find. */
    public List<SocialLink> all() {
        return settings.find(SETTING).map(s -> json.readValue(s, new TypeReference<List<SocialLink>>() {})).orElse(List.of());
    }

    /** Checks each link and stores the list in place of the earlier one. Calls webAddress and StoreSettings.save. */
    void replace(List<SocialLink> links) {
        settings.save(SETTING, json.writeValueAsString(
                links.stream().map(l -> new SocialLink(l.name().strip(), webAddress(l.url().strip()))).toList()));
    }

    /** People leave out the "https://". Any other kind of address is refused, because it could run a script when clicked. */
    private static String webAddress(String typed) {
        String url = "https://" + typed.replaceFirst("(?i)^https?://", "");
        try {
            URI parsed = new URI(url);
            if (parsed.getHost() != null && parsed.getHost().contains(".") && parsed.getUserInfo() == null
                    && parsed.getPort() <= 65535) {
                return url;
            }
        } catch (java.net.URISyntaxException e) {
            // Explained below.
        }
        throw ApiException.badRequest("\"" + typed + "\" is not a full link. Copy it from the browser, such as https://www.instagram.com/yourpage");
    }
}
