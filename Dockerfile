# ---------- Stage 1: BUILD (needs Maven + full JDK, both are big) ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Copy ONLY pom.xml first and download dependencies.
# Docker caches each step. As long as pom.xml is unchanged, this slow step is reused,
# so changing a .java file later does not download the internet again.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Now copy the source code and build the jar (tests are skipped to keep the build fast).
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- Stage 2: RUN (only a small Java runtime, no Maven, no source code) ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Do not run the app as root: if someone breaks in, they get a powerless user.
RUN useradd --system --uid 1001 spring
USER spring

# Take ONLY the finished jar from stage 1. Everything else is thrown away.
COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

# Use at most 75% of the container's memory for the Java heap.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
