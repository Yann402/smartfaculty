FROM node:22-alpine AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN --mount=type=cache,id=smartfaculty-npm,target=/root/.npm npm ci
COPY . .
# Adresses publiques vues par le navigateur, figées à la construction
ARG VITE_PASSERELLE_URL=http://localhost:8080
ARG VITE_OIDC_ISSUER=http://localhost:9000
RUN npm run build

# Image sans privilège : nginx n'y tourne pas en root
FROM nginxinc/nginx-unprivileged:1.29-alpine
ARG VITE_PASSERELLE_URL=http://localhost:8080
ARG VITE_OIDC_ISSUER=http://localhost:9000
ENV PASSERELLE_URL=$VITE_PASSERELLE_URL OIDC_ISSUER=$VITE_OIDC_ISSUER
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /src/dist /usr/share/nginx/html
EXPOSE 3000
