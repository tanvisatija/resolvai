#!/bin/sh
# Prepares the attachment directory before dropping to the unprivileged app user.
#
# Railway (and Docker generally) mounts a volume owned by root, so a container that has already
# switched to a non-root USER cannot create anything inside it. Running this as root first, then
# handing off with su-exec, keeps the JVM unprivileged without losing write access to the volume.
set -e

ATTACHMENTS_DIR="${ATTACHMENTS_STORAGE_PATH:-/app/data/attachments}"
mkdir -p "$ATTACHMENTS_DIR"
chown -R resolveai:resolveai "$ATTACHMENTS_DIR"

exec su-exec resolveai java ${JAVA_OPTS} -jar /app/app.jar
