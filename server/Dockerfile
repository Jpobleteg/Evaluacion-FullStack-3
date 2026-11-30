FROM node:22-alpine
ENV TZ=America/Santiago
WORKDIR /app
COPY server/package*.json ./
RUN npm ci
COPY server ./server
COPY src/lib/data.ts ./src/lib/data.ts
WORKDIR /app/server
RUN npm run build
EXPOSE 3000
CMD ["npm", "start"]
