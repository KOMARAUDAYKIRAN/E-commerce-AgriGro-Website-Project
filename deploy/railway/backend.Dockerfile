FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY agriBazaar-backend/pom.xml .
COPY agriBazaar-backend/src ./src
RUN mvn -B -ntp -DskipTests package

FROM eclipse-temurin:21-jre-jammy
RUN groupadd -g 10001 agrigro && useradd -m -u 10001 -g 10001 agrigro \
    && mkdir -p /opt/agrigro /var/lib/agrigro/uploads \
    && chown -R agrigro:agrigro /opt/agrigro /var/lib/agrigro
WORKDIR /opt/agrigro
COPY --from=build /build/target/agriBazaar-backend-0.0.1-SNAPSHOT.jar app.jar
# Railway mounts a fresh volume owned by root. Initialize only the uploads directory,
# then drop all privileges before starting Java.
COPY deploy/railway/backend-start.sh /opt/agrigro/backend-start.sh
RUN chmod 755 /opt/agrigro/backend-start.sh && command -v setpriv
EXPOSE 8083
ENTRYPOINT ["/opt/agrigro/backend-start.sh"]
