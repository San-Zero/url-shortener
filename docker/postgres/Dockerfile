# syntax=docker/dockerfile:1
FROM postgres:16.16-trixie

RUN apt-get update \
 && apt-get install -y --no-install-recommends pgbackrest ca-certificates \
 && rm -rf /var/lib/apt/lists/*
