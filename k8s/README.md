# Déploiement Kubernetes — TripMint (`US-T20`)

Manifests déclaratifs de référence pour déployer **TripMint** (back-end Spring Boot 4 / Java 25 + front-end Angular 22 / Nginx) sur un cluster Kubernetes avec base PostgreSQL 18 managée.

## Fichiers
* `configmap.yaml` : configuration **non sensible** (`SPRING_PROFILES_ACTIVE`, `FLIGHT_PROVIDER_TYPE`, cron alertes, TTL JWT).
* `secret.example.yaml` : modèle des variables **sensibles** (`DB_*`, `JWT_SECRET`, `DUFFEL_ACCESS_TOKEN`). Ne jamais commiter de vrai secret.
* `backend-deployment.yaml` : `Deployment` (2 réplicas, probes `readiness`/`liveness` sur `/api/v1/health`, `requests`/`limits`) + `Service` `ClusterIP` (`tripmint-backend:8080`).
* `frontend-deployment.yaml` : `Deployment` Nginx (2 réplicas, proxy `/api/` vers `http://tripmint-backend:8080`) + `Service` `ClusterIP`.

## Application manuelle
```bash
# 1. Créer le Secret (ne pas utiliser secret.example.yaml tel quel)
kubectl create secret generic tripmint-secrets \
  --from-literal=DB_URL='jdbc:postgresql://...' \
  --from-literal=DB_USERNAME='...' \
  --from-literal=DB_PASSWORD='...' \
  --from-literal=JWT_SECRET='...' \
  --from-literal=DUFFEL_ACCESS_TOKEN='...'

# 2. Appliquer la config et les déploiements
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/backend-deployment.yaml
kubectl apply -f k8s/frontend-deployment.yaml
```

> **Note scale (2 réplicas) :** avec `replicas: 2`, le cache mémoire LRU `CachingFlightProvider` devient propre à chaque Pod ; en production multi-réplicas, basculer vers **Redis** (et externaliser l'élection du scheduler `@Scheduled` ou le déplacer en `CronJob` K8s).
