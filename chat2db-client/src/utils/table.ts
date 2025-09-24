export function buildTableLabel(db?: string, table?: string) {
  if (!table) {
    return '';
  }
  return db ? `${db}.${table}` : table;
}
