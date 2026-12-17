package zin.rashidi.boot.test.awsemulator.document;

public record DocumentContent(
        String contentType,
        byte[] bytes
) {
}
