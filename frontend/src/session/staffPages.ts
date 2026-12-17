import type { StaffRole } from "../api/staff";

export interface StaffPage {
  path: string;
  label: string;
  group: "Operação" | "Gestão" | "Administração";
  roles?: StaffRole[];
}

export const STAFF_PAGES: StaffPage[] = [
  { path: "/painel/frota", label: "Frota", group: "Operação", roles: ["COORDINATOR", "TECHNICIAN"] },
  {
    path: "/painel/frota/gestao",
    label: "Gestão da frota",
    group: "Operação",
    roles: ["COORDINATOR", "TECHNICIAN"],
  },
  { path: "/painel/viagens", label: "Viagens em curso", group: "Operação", roles: ["COORDINATOR"] },
  { path: "/painel/bilhetes", label: "Bilhetes de manutenção", group: "Operação", roles: ["COORDINATOR"] },
  { path: "/painel/meus-bilhetes", label: "Os meus bilhetes", group: "Operação", roles: ["TECHNICIAN"] },
  {
    path: "/painel/indicadores",
    label: "Indicadores",
    group: "Gestão",
    roles: ["ADMINISTRATOR", "COORDINATOR", "CLIENT_MANAGER"],
  },
  {
    path: "/painel/metricas",
    label: "Métricas técnicas",
    group: "Gestão",
    roles: ["ADMINISTRATOR", "COORDINATOR", "CLIENT_MANAGER"],
  },
  {
    path: "/painel/contrato",
    label: "Contrato",
    group: "Gestão",
    roles: ["ADMINISTRATOR", "COORDINATOR", "CLIENT_MANAGER"],
  },
  {
    path: "/painel/regras",
    label: "Regras de uso",
    group: "Gestão",
    roles: ["ADMINISTRATOR", "CLIENT_MANAGER"],
  },
  { path: "/painel/contas", label: "Contas de staff", group: "Administração", roles: ["ADMINISTRATOR"] },
  { path: "/admin/estadias", label: "Importar estadias", group: "Administração", roles: ["ADMINISTRATOR"] },
];

export function rolesOf(path: string): StaffRole[] | undefined {
  return STAFF_PAGES.find((page) => page.path === path)?.roles;
}

export function pagesFor(role: StaffRole): StaffPage[] {
  return STAFF_PAGES.filter((page) => page.roles === undefined || page.roles.includes(role));
}
