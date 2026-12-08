package ee.taltech.icd0011.anime_guesser.filters;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Slf4j
@Component
public class RequestLoggingFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {

        String requestId = UUID.randomUUID().toString();

        MDC.put("requestId", requestId);
        res.setHeader("X-Request-Id", requestId);

        try {
            log.info("Incoming {} {}", req.getMethod(), req.getRequestURI());
            chain.doFilter(req, res);
        } finally {
            log.info("Completed {} {} -> {}",
                    req.getMethod(), req.getRequestURI(), res.getStatus());
            MDC.remove("requestId");
        }
    }

}

