package zin.rashidi.boot.security.methodauthorization.access;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/csrf")
class CsrfResource {

    @GetMapping
    CsrfToken csrf(CsrfToken token) {
        return token;
    }

}
