# Erst bauen, dann nur das Ergebnis in einen schlanken nginx kopieren.
FROM node:22-alpine AS bau
WORKDIR /app
COPY package.json ./
RUN npm install
COPY . .
RUN npm run build

FROM nginx:alpine
COPY --from=bau /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
