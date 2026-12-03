// Verifica en SonarQube que no existan issues abiertos ni security hotspots pendientes
// de severidad/probabilidad media o superior. Complementa el quality gate "Banca-Gate".
//
// Variables: SONAR_HOST_URL (default http://localhost:9000), SONAR_TOKEN, SONAR_PROJECT_KEY.

const host = process.env.SONAR_HOST_URL ?? 'http://localhost:9000';
const token = process.env.SONAR_TOKEN;
const project = process.env.SONAR_PROJECT_KEY ?? 'banca-microservicios';

if (!token) {
  console.error('Falta SONAR_TOKEN');
  process.exit(2);
}

const auth = 'Basic ' + Buffer.from(`${token}:`).toString('base64');

async function get(path) {
  const res = await fetch(`${host}${path}`, { headers: { Authorization: auth } });
  if (!res.ok) {
    throw new Error(`${res.status} ${res.statusText} en ${path}`);
  }
  return res.json();
}

const issues = await get(
  `/api/issues/search?components=${project}&impactSeverities=MEDIUM,HIGH,BLOCKER` +
    `&issueStatuses=OPEN,CONFIRMED&ps=100`,
);

const hotspots = await get(`/api/hotspots/search?project=${project}&status=TO_REVIEW&ps=500`);
const riskyHotspots = (hotspots.hotspots ?? []).filter((h) =>
  ['HIGH', 'MEDIUM'].includes(h.vulnerabilityProbability),
);

for (const i of issues.issues ?? []) {
  const severities = (i.impacts ?? []).map((x) => `${x.softwareQuality}:${x.severity}`).join(',');
  console.error(`  [issue]   ${severities}  ${i.component.split(':').pop()}:${i.line ?? '-'}  ${i.message}`);
}
for (const h of riskyHotspots) {
  console.error(`  [hotspot] ${h.vulnerabilityProbability}  ${h.component.split(':').pop()}:${h.line ?? '-'}  ${h.message}`);
}

const total = (issues.total ?? 0) + riskyHotspots.length;
if (total > 0) {
  console.error(`SonarQube: ${issues.total} issue(s) y ${riskyHotspots.length} hotspot(s) de severidad media o superior.`);
  process.exit(1);
}
console.log('SonarQube: 0 issues y 0 hotspots de severidad media o superior.');
