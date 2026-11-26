# The built UI as static files (ADR 0025). jwebserver comes with the JRE the services already use (ADR 0023),
# so this image needs no other download. Dev grade: no compression or cache headers; staging gets nginx.
# Build: npm run image (ng build, then docker build)
FROM eclipse-temurin:25-jre
COPY dist/frontend/browser /srv
USER 185
EXPOSE 8080
ENTRYPOINT ["jwebserver", "--bind-address", "0.0.0.0", "--port", "8080", "--directory", "/srv", "--output", "info"]
