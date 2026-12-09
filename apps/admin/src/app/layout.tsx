import type { Metadata } from 'next';
import AdminShell from '@/components/AdminShell';
import './globals.css';

export const metadata: Metadata = {
  title: 'VikaLabs Diary Admin — Governance & Telemetry Console',
  description: 'Executive admin console for Daily Diary AI on diary.vikalabs.in'
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body className="min-h-screen antialiased selection:bg-[#3D281D] selection:text-white">
        <AdminShell>{children}</AdminShell>
      </body>
    </html>
  );
}
