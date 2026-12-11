# Build: from the repo root, `docker build -f kennel/Dockerfile -t scout-kennel .`
# Run:   `docker run --rm -p 8080:8080 -e KENNEL_LOG_SALT=change-me scout-kennel`
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
ENV KENNEL_ONLY=1
COPY . .
RUN ./gradlew :kennel:installDist --no-daemon --console=plain -q

FROM eclipse-temurin:21-jre
# Run as a plain user, read-only app files.
RUN useradd --system --uid 10001 kennel
COPY --from=build /src/kennel/build/install/kennel /opt/kennel
USER kennel
ENV PORT=8080
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET /health HTTP/1.0\\r\\n\\r\\n' >&3 && grep -q ok <&3"]
ENTRYPOINT ["/opt/kennel/bin/kennel"]
