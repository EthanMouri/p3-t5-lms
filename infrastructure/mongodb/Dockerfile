FROM mongo:8.0
COPY --chmod=0644 initialize-content-database.js /docker-entrypoint-initdb.d/01-initialize-content-database.js
COPY --chmod=0644 development-data/ /docker-entrypoint-initdb.d/
COPY --chmod=0644 verify-content-development-data.js /docker-entrypoint-initdb.d/03-verify-content-development-data.js
COPY --chmod=0644 create-content-service-account.js /docker-entrypoint-initdb.d/04-create-content-service-account.js

# Enable authenticated local replica-set transactions after standard initialization.
COPY --chmod=0755 start-content-mongodb.sh /usr/local/bin/start-content-mongodb.sh
COPY --chmod=0755 check-content-mongodb-health.sh /usr/local/bin/check-content-mongodb-health.sh
ENTRYPOINT ["/usr/local/bin/start-content-mongodb.sh"]
CMD ["mongod"]
