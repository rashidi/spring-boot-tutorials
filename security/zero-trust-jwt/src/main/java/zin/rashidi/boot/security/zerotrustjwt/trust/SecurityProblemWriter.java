package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface SecurityProblemWriter {

    void writeUnauthorized(HttpServletRequest request, HttpServletResponse response, String detail) throws IOException;

    void writeForbidden(HttpServletRequest request, HttpServletResponse response, String detail) throws IOException;

}
