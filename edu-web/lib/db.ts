import { PrismaClient } from "@prisma/client";
import { PrismaNeon } from "@prisma/adapter-neon";
import { CATALOG_MODELS, bustCatalog } from "./cache";

const WRITE_OPS = new Set([
  "create", "createMany", "createManyAndReturn",
  "update", "updateMany", "updateManyAndReturn",
  "upsert", "delete", "deleteMany",
]);

const globalForPrisma = globalThis as unknown as { prisma: ReturnType<typeof makeClient> };

function makeClient() {
  // Prisma 6's Neon adapter takes a PoolConfig and manages the pool itself
  // (in Prisma 5 it took a pre-built @neondatabase/serverless Pool).
  const adapter = new PrismaNeon({ connectionString: process.env.DATABASE_URL });
  return new PrismaClient({
    adapter,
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
