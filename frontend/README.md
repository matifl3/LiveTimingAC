# Frontend

Página de la sala. Desde `frontend/`: `npm ci`, `npx ng serve` y `npx ng test --watch=false`.

Para ver una sala: en `backend/`, `./mvnw spring-boot:run -Dspring-boot.run.arguments=--livetiming.origen-publico=http://localhost:4200`; después `npx ng serve` y abrir `http://localhost:4200/s/` más los primeros 16 caracteres de la clave.
