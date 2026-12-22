import { PrismaClient } from "@prisma/client";
import { CATALOG_MODELS, bustCatalog } from "./cache";

const WRITE_OPS = new Set([
  "create", "createMany", "createManyAndReturn",
  "update", "updateMany", "updateManyAndReturn",
  "upsert", "delete", "deleteMany",
]);

const globalForPrisma = globalThis as unknown as { prisma: ReturnType<typeof makeClient> };

function makeClient() {
  // Plain Prisma engine over Supabase's transaction pooler (DATABASE_URL, port
  // 6543, ?pgbouncer=true). Migrations use DIRECT_URL (session pooler, 5432).
  return new PrismaClient({
    log: process.env.NODE_ENV === "development" ? ["error"] : [],
  }).$extends({
    // Any write to a catalog model expires the cached public pages (lib/cache.ts),
    // so admin edits show up immediately without every caller remembering to.
    query: {
      $allModels: {
        async $allOperations({ model, operation, args, query }) {
          const result = await query(args);
          if (WRITE_OPS.has(operation) && CATALOG_MODELS.has(model)) bustCatalog();
          return result;
        },
      },
    },
  });
}

export const db = globalForPrisma.prisma ?? makeClient();

if (process.env.NODE_ENV !== "production") globalForPrisma.prisma = db;
