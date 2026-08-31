.PHONY: setup dev build test lint e2e seed clean

# Prefer Maven Wrapper; fall back to PATH mvn
MVN = $(if $(wildcard backend/mvnw),./mvnw,mvn)
MVN_CMD = $(if $(wildcard backend/mvnw.cmd),mvnw.cmd,$(MVN))

setup:
	@echo "Setting up ResolveAI..."
	@cp -n .env.example .env 2>/dev/null || copy .env.example .env 2>nul || true
	cd backend && (./mvnw -q -DskipTests package || mvnw.cmd -q -DskipTests package || mvn -q -DskipTests package)
	cd notification-service && npm ci
	cd dashboard && npm ci
	@echo "Setup complete. Copy .env.example to .env if not done."

dev:
	docker compose up --build

build:
	cd backend && (./mvnw -q -DskipTests package || mvnw.cmd -q -DskipTests package || mvn -q -DskipTests package)
	cd notification-service && npm run build
	cd dashboard && npm run build

test:
	cd backend && (./mvnw -q test || mvnw.cmd -q -DskipTests=false test || mvn -q test)
	cd notification-service && npm test
	cd dashboard && npm test

lint:
	cd backend && (./mvnw -q -DskipTests compile || mvnw.cmd -q -DskipTests compile || mvn -q -DskipTests compile)
	cd notification-service && npm run lint && npm run typecheck
	cd dashboard && npm run lint && npm run typecheck

e2e:
	cd dashboard && npm run e2e

seed:
	@echo "Seed data is loaded via Flyway V2 migration on backend startup (SEED_ENABLED=true)"

clean:
	cd backend && (./mvnw -q clean || mvnw.cmd -q clean || mvn -q clean)
	cd notification-service && rm -rf dist node_modules/.cache 2>/dev/null || true
	cd dashboard && rm -rf .next out node_modules/.cache 2>/dev/null || true
	@echo "Cleaned build artifacts. Database volumes preserved."
