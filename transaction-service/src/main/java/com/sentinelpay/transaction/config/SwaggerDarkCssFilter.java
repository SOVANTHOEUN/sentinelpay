package com.sentinelpay.transaction.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.*;
import java.nio.charset.StandardCharsets;

@Component
public class SwaggerDarkCssFilter extends OncePerRequestFilter {

    private static final String SCRIPT_TAG =
            "<script src=\"/swagger-theme.js\"></script>\n</head>";

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain)
            throws ServletException, IOException {

        if (!request.getRequestURI().endsWith("/swagger-ui/index.html")) {
            chain.doFilter(request, response);
            return;
        }

        BodyBufferingResponse buffered = new BodyBufferingResponse(response);
        chain.doFilter(request, buffered);

        String html = buffered.getCapturedBody();
        String modified = html.contains("</head>")
                ? html.replace("</head>", SCRIPT_TAG)
                : html;

        byte[] bytes = modified.getBytes(StandardCharsets.UTF_8);
        response.setContentLength(bytes.length);
        response.getOutputStream().write(bytes);
    }

    private static class BodyBufferingResponse extends HttpServletResponseWrapper {

        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        private final PrintWriter writer;
        private final ServletOutputStream outputStream;

        BodyBufferingResponse(HttpServletResponse response) throws IOException {
            super(response);
            this.outputStream = new ByteArrayServletOutputStream(buffer);
            this.writer = new PrintWriter(new OutputStreamWriter(buffer, StandardCharsets.UTF_8));
        }

        @Override public ServletOutputStream getOutputStream() { return outputStream; }
        @Override public PrintWriter getWriter() { return writer; }
        @Override public void flushBuffer() { writer.flush(); }

        String getCapturedBody() {
            writer.flush();
            return buffer.toString(StandardCharsets.UTF_8);
        }
    }

    private static class ByteArrayServletOutputStream extends ServletOutputStream {
        private final OutputStream target;
        ByteArrayServletOutputStream(OutputStream target) { this.target = target; }
        @Override public boolean isReady() { return true; }
        @Override public void setWriteListener(WriteListener l) {}
        @Override public void write(int b) throws IOException { target.write(b); }
        @Override public void write(byte[] b, int off, int len) throws IOException { target.write(b, off, len); }
    }
}
