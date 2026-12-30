FROM node:22-alpine AS admin
WORKDIR /build
COPY admin-dashboard/package.json admin-dashboard/package-lock.json admin-dashboard/.npmrc ./
RUN npm ci --no-audit --no-fund
COPY admin-dashboard/public ./public
COPY admin-dashboard/src ./src
ENV REACT_APP_API_BASE_URL=/api
ENV INLINE_RUNTIME_CHUNK=false
RUN npm run build

FROM nginx:stable-alpine
COPY deploy/railway/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=admin /build/build/ /srv/admin/
# Copy only browser assets; do not publish JSP sources, tests, nested repositories, or other files.
COPY agriBazzar-frontend/ /tmp/customer/
RUN mkdir -p /srv/customer \
 && cp /tmp/customer/*.html /tmp/customer/*.css /tmp/customer/darkMode.js /srv/customer/ \
 && cp -R /tmp/customer/js /tmp/customer/css /srv/customer/ \
 && rm -f /srv/customer/dark-mode-test.html /srv/customer/js/demo.js \
 && rm -rf /tmp/customer
EXPOSE 8080 8081
