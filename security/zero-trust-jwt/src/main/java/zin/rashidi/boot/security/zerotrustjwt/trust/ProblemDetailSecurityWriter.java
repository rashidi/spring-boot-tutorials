package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.io.IOException;
import java.net.URI;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
class ProblemDetailSecurityWriter implements SecurityProblemWriter {

    private static final URI UNAUTHORIZED_TYPE = URI.create("https://rashidi.zin.my/problems/unauthorized");
    private static final URI FORBIDDEN_TYPE = URI.create("https://rashidi.zin.my/problems/access-denied");

    private final ObjectMapper objectMapper;

    ProblemDetailSecurityWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void writeUnauthorized(HttpServletRequest request, HttpServletResponse response, String detail)
            throws IOException {
        writeProblem(request, response, HttpStatus.UNAUTHORIZED, "Unauthorized", UNAUTHORIZED_TYPE, detail);
    }

    @Override
    public void writeForbidden(HttpServletRequest request, HttpServletResponse response, String detail)
            throws IOException {
        writeProblem(request, response, HttpStatus.FORBIDDEN, "Access Denied", FORBIDDEN_TYPE, detail);
    }

    private void writeProblem(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String title,
            URI type,
            String detail
    ) throws IOException {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(type);
        problem.setInstance(URI.create(request.getRequestURI()));
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }

}
