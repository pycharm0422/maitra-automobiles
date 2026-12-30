package in.maitraautomobiles.store.common;

import jakarta.validation.constraints.NotBlank;

public record StatusInput(@NotBlank(message = "Choose a status.") String status) {}
