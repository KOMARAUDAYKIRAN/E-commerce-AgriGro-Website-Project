#!/bin/sh
set -eu
mkdir -p /var/lib/agrigro/uploads
chown 10001:10001 /var/lib/agrigro/uploads
chmod 750 /var/lib/agrigro/uploads
exec setpriv --reuid=10001 --regid=10001 --clear-groups java -jar /opt/agrigro/app.jar
