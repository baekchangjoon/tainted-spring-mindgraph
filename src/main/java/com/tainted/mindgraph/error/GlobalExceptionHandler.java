package com.tainted.mindgraph.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final MediaType PROBLEM_JSON = MediaType.valueOf("application/problem+json");

    @ExceptionHandler(GraphNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(GraphNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Graph not found", ex.getMessage());
    }

    private ResponseEntity<Map<String, Object>> problem(HttpStatus status, String title, String detail) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", title);
        body.put("status", status.value());
        body.put("detail", detail);
        return ResponseEntity.status(status).contentType(PROBLEM_JSON).body(body);
    }
}
