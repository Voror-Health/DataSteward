package org.voror.auth.casdoor;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ValveBase;

import java.io.IOException;
import java.security.Principal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * TEST STAND-IN for the real Casdoor valve (same class name, so the webapp's real META-INF/context.xml loads it in
 * the embedded Tomcat; test classes come before the provided valve jar). Instead of validating a Casdoor token it takes
 * the user from {@code X-Test-User} and the roles from {@code X-Test-Roles}. Otherwise it behaves like the real valve
 * (voror/casdoor-tomcat-valve): {@code protected_paths} from the context-params, default {@code /api/,/machine-api/};
 * 401 on a protected path without a user; everything else (incl. {@code /public/}) passes through unauthenticated.
 * DataSteward's web.xml sets no {@code required_roles}, so no role check is made here.
 */
public class CasdoorAuthenticatorValve extends ValveBase {

    private List<String> protectedPaths() {
        String value = ((org.apache.catalina.Context) getContainer()).findParameter("protected_paths");
        if (value == null || value.isBlank()) {
            return List.of("/api/", "/machine-api/");
        }
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    @Override
    public void invoke(Request request, Response response) throws IOException, ServletException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean isProtected = protectedPaths().stream().anyMatch(path::startsWith);

        String user = request.getHeader("X-Test-User");
        if (user == null) {
            if (isProtected) {
                response.sendError(401, "Missing or invalid Authorization header");
                return;
            }
            getNext().invoke(request, response);
            return;
        }

        String rolesHeader = request.getHeader("X-Test-Roles");
        Set<String> roles = rolesHeader == null ? Set.of()
                : Arrays.stream(rolesHeader.split(",")).map(String::trim).collect(Collectors.toSet());
        Principal principal = () -> user;
        request.setRequest(new HttpServletRequestWrapper(request.getRequest()) {
            @Override public Principal getUserPrincipal() { return principal; }
            @Override public String getRemoteUser() { return user; }
            @Override public boolean isUserInRole(String role) { return roles.contains(role); }
        });
        getNext().invoke(request, response);
    }
}
