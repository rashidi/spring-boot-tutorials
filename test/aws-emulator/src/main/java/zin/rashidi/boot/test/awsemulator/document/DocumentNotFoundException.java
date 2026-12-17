package zin.rashidi.boot.test.awsemulator.document;

class DocumentNotFoundException extends RuntimeException {

    DocumentNotFoundException(Long id) {
        super("Document not found: " + id);
    }

}
