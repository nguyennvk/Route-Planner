// Settings for ng serve and ng test. The production build swaps this file for environment.production.ts
// (fileReplacements in angular.json), the way Spring picks application-prod.properties over the defaults.

export const environment = {
  // Where the API lives. Empty = same host as the page: ng serve forwards /api and /ws to localhost:8088
  // through proxy.conf.json
  apiUrl: '',
};
