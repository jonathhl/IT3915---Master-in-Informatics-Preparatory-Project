FROM debian:bookworm-slim

ARG COZO_VERSION=0.7.6
ARG TARGETARCH=amd64

RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates curl jq socat libjemalloc2 \
    && rm -rf /var/lib/apt/lists/*

# Cozo has no official image, so the released standalone binary is used
RUN case "${TARGETARCH}" in \
        amd64) COZO_ARCH=x86_64 ;; \
        arm64) COZO_ARCH=aarch64 ;; \
        *) echo "Unsupported architecture: ${TARGETARCH}"; exit 1 ;; \
    esac \
    && curl -fsSL https://github.com/cozodb/cozo/releases/download/v${COZO_VERSION}/cozo-${COZO_VERSION}-${COZO_ARCH}-unknown-linux-gnu.gz \
        | gunzip > /usr/local/bin/cozo \
    && chmod +x /usr/local/bin/cozo

COPY docker-entrypoint.sh cozo-query.sh /usr/local/bin/
RUN chmod +x /usr/local/bin/docker-entrypoint.sh /usr/local/bin/cozo-query.sh

EXPOSE 9070
ENTRYPOINT ["docker-entrypoint.sh"]
