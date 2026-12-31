package in.maitraautomobiles.store.social;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.StoreSettings;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class SocialLinksTest {
    private final StoreSettings settings = mock(StoreSettings.class);
    private final SocialLinks links = new SocialLinks(settings, JsonMapper.builder().build());
    private String stored;

    @BeforeEach
    void rememberWhatIsSaved() {
        when(settings.find(anyString())).thenAnswer(x -> Optional.ofNullable(stored));
        doAnswer(x -> stored = x.getArgument(1)).when(settings).save(anyString(), anyString());
    }

    @Test
    void pagesComeBackInTheirOrderWithHttps() {
        assertThat(links.all()).isEmpty();
        var answer = new AdminSocialController(links).replace(new AdminSocialController.Links(List.of(
                new SocialLink(" Instagram ", "www.instagram.com/maitra"), new SocialLink("Facebook", "HTTP://facebook.com/maitra?a=1"))));
        assertThat(answer).containsExactly(new SocialLink("Instagram", "https://www.instagram.com/maitra"),
                new SocialLink("Facebook", "https://facebook.com/maitra?a=1")).isEqualTo(links.all());
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "data:text/html,x", "maitra", "https://", "https://user@facebook.com", "face book.com",
            "https://facebook.com:99999/maitra"})
    void aLinkThatABrowserCannotOpenSafelyIsRefused(String url) {
        assertThatThrownBy(() -> links.replace(List.of(new SocialLink("Page", url)))).isInstanceOf(ApiException.class)
                .hasMessageContaining("not a full link");
        verify(settings, never()).save(any(), any());
    }
}
