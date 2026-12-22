# The Render server, packaged by ./mvnw package: dist/server.mjs is bundled and needs no node_modules. Built from the
# project root:
#   docker build -t <image> ui-hono
# The Node version is the one in pom.xml (node.version).
FROM node:26.13.1-slim
WORKDIR /app
COPY dist/ ./
USER 10001
CMD ["node", "server.mjs"]
