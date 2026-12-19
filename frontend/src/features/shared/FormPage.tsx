import type { ReactNode } from "react";
import { Card, CardContent, CardHeader } from "@/components/ui/card";

// A page that is one short form (log in, register, create): a narrow card in the middle.
// The title stays an <h1>, which the tests and screen readers look for.
export function FormPage({ title, children }: { title: string; children: ReactNode }) {
  return (
    <Card className="mx-auto w-full max-w-md">
      <CardHeader>
        <h1>{title}</h1>
      </CardHeader>
      <CardContent className="grid gap-4">{children}</CardContent>
    </Card>
  );
}
