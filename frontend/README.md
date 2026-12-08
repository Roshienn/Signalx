# SignalX frontend

The SignalX dashboard uses React and Vite. It calls protected Incident and Alert APIs through the API Gateway; the Vite development server proxies `/api` requests to `http://localhost:8083`.

## Run locally

Start the Incident Service and the Docker Compose services first. In PowerShell, from the project root:

```powershell
Set-Location .\frontend
npm install
npm run dev
```

Open the local address printed by Vite, usually `http://localhost:5173`.

## Connect to the Gateway

Paste a short-lived Bearer JWT into the dashboard's Gateway connection field. The token remains in browser memory and is cleared when you disconnect or reload the page. The dashboard does not store a JWT or `JWT_SECRET`; never put either in frontend source or a `VITE_*` variable.

The protected endpoints are:

- `GET /api/incidents` and `POST /api/incidents`
- `GET /api/alerts` and `POST /api/alerts`

When an incident is submitted, the Incident Service assesses its severity. The dashboard then calls the Alert Service's existing alert-creation endpoint once to publish the notification event. If that second request fails, the incident remains saved; check the alert feed before attempting anything manually because another alert request can create a duplicate event.

The dashboard refreshes both lists every 15 seconds. The current backend exposes no WebSocket or server-sent-event stream, so updates are polled rather than pushed to the browser.
