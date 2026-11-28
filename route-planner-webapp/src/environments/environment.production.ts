// Used by ng build (the production configuration). Baked into the JS at build time, so changing it
// means rebuilding and redeploying. Not a secret: anyone can read it in the browser's DevTools.

export const environment = {
  // The deployed API, no trailing slash. The frontend and API are on different hosts, so the API's
  // FRONTEND_ORIGINS must list this site's address or the browser blocks every request (CORS)
  apiUrl: 'https://route-planner-5sqc.onrender.com',
};
