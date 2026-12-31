package in.maitraautomobiles.store.common;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.DatabaseTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class StoreSettingsTest extends DatabaseTest {
    @Autowired StoreSettings settings;

    @Test
    void aSettingIsStoredReplacedAndRemoved() {
        assertThat(settings.find("colour")).isEmpty();
        settings.save("colour", "red");
        settings.save("colour", "blue");
        settings.save("size", "large");
        assertThat(settings.find("colour")).contains("blue");
        settings.remove("colour");
        assertThat(settings.find("colour")).isEmpty();
        assertThat(settings.find("size")).contains("large");
    }
}
