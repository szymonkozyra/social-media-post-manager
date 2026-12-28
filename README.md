# Social Media Post Manager

Containerized three-tier microservice application for managing social media posts, built with Java Spring Boot, PostgreSQL, Nginx, Docker Compose, and Kubernetes (GitOps).

## Architecture

The system separates application source code from cluster manifests:

- **Application repository (this repo):** Backend (`Spring Boot`), frontend (`Nginx`), Dockerfiles, and `compose.yaml`. Builds and pushes container images to Docker Hub.
- **GitOps repository:** [`social-media-gitops`](https://github.com/szymonkozyra/social-media-gitops) (`k8s-manifests/`). Holds the declarative Kubernetes manifests for cluster deployment (compatible with ArgoCD or manual `kubectl apply`).

### Components

1. **Frontend (`Nginx`):** Static UI served by `nginxinc/nginx-unprivileged:1.27-alpine` (non-root UID/GID `101:101`).
2. **Backend (`Java 17 / Spring Boot 3.5.6`):** REST API (`/api/v1/posts`) with DTO validation, RFC-style `ProblemDetail` error handling, and Swagger UI, running on `eclipse-temurin:17-jre-alpine` (non-root UID/GID `1000:1000`).
3. **Database (`PostgreSQL`):** Isolated relational store deployed as a `StatefulSet` in Kubernetes with persistent storage.

![Kubernetes Architecture Diagram](images/nowa_architektura_k8s.png)

## Kubernetes Architecture and Security Controls

All Kubernetes manifests live in [`social-media-gitops/k8s-manifests`](https://github.com/szymonkozyra/social-media-gitops/tree/main/k8s-manifests).

| Layer / Control | Kubernetes Resource | Configuration & Rationale |
| :--- | :--- | :--- |
| **Namespace** | `social-media-prod` | Isolates application resources from `default` and `kube-system` and scopes `ResourceQuota` limits. |
| **Compute (Stateless)** | `app-deployment`, `frontend-deployment` | `Deployment` objects with `RollingUpdate` (`maxUnavailable: 25%` on `replicas: 1`). |
| **Compute (Stateful)** | `db-statefulset` | `StatefulSet` providing stable pod identity and deterministic binding to persistent storage. |
| **Storage** | `postgres-pvc` | `1Gi` `PersistentVolumeClaim` (`ReadWriteOnce`) decoupling database state from pod lifecycle. |
| **Internal Networking** | `db-service`, `app-service`, `frontend-service` | All services use `ClusterIP`; no component is exposed directly via `NodePort`. |
| **Ingress Routing** | `social-media-ingress` | Single HTTP entrypoint for `post-manager.local`: `/api`, `/swagger-ui`, and `/v3/api-docs` route to `app-service:8080`; `/` routes to `frontend-service:8080`. |
| **Network Isolation** | `db-network-policy` | Ingress-only `NetworkPolicy` allowing TCP traffic to pods labeled `app: db` on port `5432` **exclusively** from pods labeled `app: backend`. Requires a NetworkPolicy-capable CNI (e.g., Calico). |
| **Resource Limits** | `project-quota` + container `resources` | Every container defines CPU/memory `requests` and `limits` to prevent noisy-neighbor exhaustion. `ResourceQuota` caps `social-media-prod` at `1` CPU / `1Gi` RAM requests and `2` CPU / `2Gi` RAM limits. |
| **Pod Hardening** | `securityContext` (backend & frontend) | `runAsNonRoot: true`, explicit UID/GID (`1000:1000` backend, `101:101` frontend), `automountServiceAccountToken: false`, `seccompProfile.type: RuntimeDefault`, `allowPrivilegeEscalation: false`, `capabilities.drop: ["ALL"]`. |
| **Health Checks** | `livenessProbe` / `readinessProbe` | HTTP probes on `/api/v1/posts` (backend) and `/` (frontend); `pg_isready` exec probes on PostgreSQL. |
| **Configuration** | `app-config`, `db-credentials` | Non-sensitive DB connection settings live in `ConfigMap`; credentials live in `Secret`. |

### Important Security Notes

- **Secrets and Base64:** Kubernetes `Secret` objects store values encoded in **Base64, which is encoding, not encryption**. The password committed in `social-media-gitops/k8s-manifests/01-config.yaml` (`MTIz`) and the defaults in `compose.yaml` (`123`) are dummy credentials intended strictly for local Minikube and Docker Compose testing. Production deployments must use etcd encryption at rest and an external secret manager (e.g., External Secrets Operator, Sealed Secrets, or HashiCorp Vault) instead of committing secrets to Git.
- **RollingUpdate vs. High Availability:** With `replicas: 1`, `maxUnavailable: 25%` rounds down to `0` and default `maxSurge: 25%` rounds up to `1`. During healthy updates, Kubernetes starts the new pod before terminating the old one, minimizing rollout downtime. However, a single replica is **not** high availability (HA) and remains a single point of failure during node loss or crashes. True HA requires `replicas >= 2`, a `PodDisruptionBudget`, and pod anti-affinity.

## Preview

![Application UI](images/app_ui.png)
![Swagger UI](images/swagger_ui.png)

## Quick Start

### Prerequisites

- Java 17 & Maven 3.9+
- Docker Desktop (with Docker Compose v2)
- For Kubernetes only: `minikube` and `kubectl`

### Option A: Docker Compose (Recommended for Local Testing)

1. Clone the repository and package the Spring Boot JAR:
   ```bash
   git clone [https://github.com/szymonkozyra/social-media-post-manager.git](https://github.com/szymonkozyra/social-media-post-manager.git)
   cd social-media-post-manager
   mvn -B clean package -DskipTests
   ```
2. Build and start all services (ports are bound to `127.0.0.1` only):
   ```bash
   docker compose up --build -d
   docker compose ps
   ```
3. Access the application:
   - Frontend: `http://localhost`
   - Swagger UI: `http://localhost:8080/swagger-ui/index.html`
   - REST API: `http://localhost:8080/api/v1/posts`
4. Stop the stack (omit `-v` to preserve the database volume):
   ```bash
   docker compose down
   ```

### Option B: Kubernetes (Minikube + GitOps Repo)

1. Clone the GitOps manifests repository alongside this project:
   ```bash
   git clone [https://github.com/szymonkozyra/social-media-gitops.git](https://github.com/szymonkozyra/social-media-gitops.git)
   ```
2. Start Minikube with Calico CNI (required to enforce `NetworkPolicy`) and enable Ingress:
   ```bash
   minikube start --cni=calico
   minikube addons enable ingress
   ```
3. Apply the manifests from the GitOps repository:
   ```bash
   kubectl apply -f social-media-gitops/k8s-manifests
   kubectl get all -n social-media-prod
   ```
   **Tip:** To avoid passing `-n social-media-prod` on every command, switch your current context namespace:
   ```bash
   kubectl config set-context --current --namespace=social-media-prod
   ```
   All pods should reach `Running` / `Ready`, PostgreSQL runs as a `StatefulSet`, and all services are `ClusterIP`.

   ![Expected Kubernetes Output](images/oczekiwany_rezultat_k8s.png)

4. Map the Ingress hostname in your hosts file (`C:\Windows\System32\drivers\etc\hosts` on Windows, `/etc/hosts` on Linux/macOS):
   ```text
   127.0.0.1 post-manager.local
   ```
5. Open a separate terminal and start the tunnel (keep it running):
   ```bash
   minikube tunnel
   ```
6. Access the application:
   - Frontend: `http://post-manager.local/`
   - Swagger UI: `http://post-manager.local/swagger-ui/index.html`
7. *(Optional)* Forward PostgreSQL locally for inspection (separate terminal):
   ```bash
   kubectl port-forward svc/db-service 5433:5432 -n social-media-prod
   ```
8. Stop Minikube when finished:
   ```bash
   minikube stop
   ```

## Building and Updating Container Images

### Backend

```bash
mvn -B clean package -DskipTests
docker build -f Dockerfile.app -t szymonkozyra/post-app:latest .
docker push szymonkozyra/post-app:latest
kubectl rollout restart deployment/app-deployment -n social-media-prod
```

### Frontend

```bash
docker build -t szymonkozyra/post-frontend:latest ./frontend
docker push szymonkozyra/post-frontend:latest
kubectl rollout restart deployment/frontend-deployment -n social-media-prod
```

## Known Limitations and Planned Improvements

- Replace mutable `:latest` tags with immutable version or Git SHA tags (and avoid `imagePullPolicy: Always` for pinned releases).
- Add `spring-boot-starter-actuator` and switch backend probes from `GET /api/v1/posts` to `/actuator/health/liveness` and `/actuator/health/readiness`.
- Enable `readOnlyRootFilesystem: true` on backend and frontend containers with dedicated `emptyDir` mounts (`/tmp`, `/var/cache/nginx`, `/var/run`).
- Apply explicit `securityContext` hardening to `db-statefulset` and add egress + backend/frontend `NetworkPolicy` rules.
- Configure TLS/HTTPS on `social-media-ingress` (e.g., via `cert-manager`).
- Scale stateless deployments (`replicas >= 2`) with a `PodDisruptionBudget` for real high availability.
- Add CI automation (GitHub Actions) for `mvn verify`, Docker Scout scanning, and manifest validation (`kubeconform`).
- Rename legacy `productcataloglab` Java package and database identifiers in a future breaking migration.