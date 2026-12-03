# Deploying SchoolRun (Free Tier: Neon + Render + Cloudflare Pages)

Follow these 3 steps in order after pushing your latest code to GitHub.

---

## Step 1: Create the PostgreSQL Database on Neon (Free)

1. Go to [neon.tech](https://neon.tech) and create a free project (e.g. `schoolrun`, region closest to Sri Lanka such as **Singapore `ap-southeast-1`**).
2. In the Neon dashboard, copy your connection details and form the JDBC URL:
   - **`DB_URL`**: `jdbc:postgresql://<your-neon-host>/neondb?sslmode=require`
   - **`DB_USER`**: your Neon role/username (e.g. `neondb_owner`)
   - **`DB_PASS`**: your Neon password

---

## Step 2: Deploy the Spring Boot Backend on Render (Free)

1. Go to [render.com](https://render.com) → **New +** → **Web Service** (or **Blueprint** using `render.yaml`) and connect your GitHub repo.
2. Configure:
   - **Root Directory**: `app`
   - **Runtime**: `Docker` (auto-detects `app/Dockerfile`)
   - **Region**: Singapore (same region as Neon for lowest latency)
   - **Instance Type**: `Free`
   - **Health Check Path**: `/api/v1/health`
3. Add these **Environment Variables**:
   - `SCHOOLRUN_DB_URL` = `jdbc:postgresql://<your-neon-host>/neondb?sslmode=require`
   - `SCHOOLRUN_DB_USER` = `<your-neon-user>`
   - `SCHOOLRUN_DB_PASS` = `<your-neon-password>`
   - `JWT_SECRET` = any random 32+ character string
   - `CORS_ALLOWED_ORIGINS` = `https://*.pages.dev,http://localhost:3000` (later narrow `https://*.pages.dev` to your exact Cloudflare Pages URL, e.g. `https://schoolrun.pages.dev`)
   - `JPA_DDL_AUTO` = `update` (auto-creates all tables on a fresh Neon DB)
   - `APP_FLYWAY_ENABLED` = `false`
4. Deploy and copy your live backend URL (e.g. `https://schoolrun-backend.onrender.com`).
5. Verify by opening `https://schoolrun-backend.onrender.com/api/v1/health` in your browser — you should see `{"status":"UP",...}`.

---

## Step 3: Deploy the React Frontend on Cloudflare Pages (Free)

1. Go to [dash.cloudflare.com](https://dash.cloudflare.com) → **Workers & Pages** → **Create** → **Pages** → **Connect to Git**.
2. Select your GitHub repo and configure:
   - **Root directory (Build configuration)**: `frontend`
   - **Build command**: `npm run build`
   - **Build output directory**: `dist`
3. Add this **Environment Variable**:
   - `VITE_API_BASE_URL` = `https://schoolrun-backend.onrender.com` *(no trailing slash)*
4. Click **Save and Deploy**. Cloudflare Pages will automatically pick up `frontend/public/_redirects` for React Router SPA navigation.
5. Once live, update `CORS_ALLOWED_ORIGINS` on Render to include your exact Cloudflare Pages URL (e.g. `https://schoolrun.pages.dev`).
