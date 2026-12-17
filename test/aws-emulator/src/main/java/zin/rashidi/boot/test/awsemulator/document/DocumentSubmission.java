package zin.rashidi.boot.test.awsemulator.document;

import jakarta.validation.constraints.NotBlank;

public record DocumentSubmission(@NotBlank String title, @NotBlank String content) {
}
