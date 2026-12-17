package zin.rashidi.boot.test.awsemulator.document;

import jakarta.validation.constraints.NotBlank;

public record CreateDocumentRequest(
        @NotBlank String title,
        @NotBlank String contentType,
        @NotBlank String content
) {
}
