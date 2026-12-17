# Runtime-only image: the jar is built locally and copied in.
# No JDK / Maven is installed, keeping the image small for a 1.6 GB server.
FROM eclipse-temurin:8-jre

WORKDIR /app
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms128m -Xmx384m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC -Duser.timezone=Asia/Shanghai"

COPY app.jar /app/app.jar

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
