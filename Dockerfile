FROM eclipse-temurin:21-jdk
WORKDIR /app

COPY src/ src/
COPY lib/ lib/
COPY web/ web/

RUN mkdir -p build && javac --release 17 -encoding UTF-8 -d build src/bms/*.java

ENV BMS_HOST=0.0.0.0
ENV BMS_PORT=10000
EXPOSE 10000

CMD ["java", "-cp", "build:lib/*", "bms.Main"]
