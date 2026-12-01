// angular.json's "loader": { ".md": "text" } turns `import text from './file.md'` into the file's contents as a string.
// This tells TypeScript what such an import gives back
declare module '*.md' {
  const text: string;
  export default text;
}
