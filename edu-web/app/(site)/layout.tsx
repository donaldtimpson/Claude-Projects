import SiteHeader from "@/components/SiteHeader";
import { ToastProvider } from "@/components/Toast";
import type { Metadata } from "next";
import { LYCEUM_APP } from "@/lib/apps";

// Safari's Smart App Banner for the Lyceum app on every public page. The Sound It
// Out and Ludus pages override this, since they are about other apps.
export const metadata: Metadata = {
  itunes: { appId: LYCEUM_APP.appStoreId },
};

export default function SiteLayout({ children }: { children: React.ReactNode }) {
  return (
    <ToastProvider>
      <SiteHeader />
      {children}
    </ToastProvider>
  );
}
