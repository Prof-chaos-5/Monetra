import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Monetra — Personal Finance & Budgeting",
  description: "Deterministic personal finance manager with guarded AI budgeting",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="en">
      <body className="min-h-screen bg-white text-[#37352F] antialiased">
        {children}
      </body>
    </html>
  );
}
