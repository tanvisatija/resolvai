import { test, expect } from "@playwright/test";

/**
 * Full product journey. Requires the Compose stack:
 *   docker compose up --build
 * and seeded demo accounts.
 *
 * These tests are skipped automatically when BACKEND_URL is unreachable.
 */

const API = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080/api/v1";

async function backendUp(request: import("@playwright/test").APIRequestContext): Promise<boolean> {
  try {
    const res = await request.get("http://localhost:8080/actuator/health", { timeout: 3000 });
    return res.ok();
  } catch {
    return false;
  }
}

test.describe("ResolveAI end-to-end journeys", () => {
  test.beforeEach(async ({ request }, testInfo) => {
    if (!(await backendUp(request))) {
      testInfo.skip(true, "Backend not running — start with docker compose up --build");
    }
  });

  test("customer signs in and sees portal", async ({ page }) => {
    await page.goto("/sign-in");
    await page.getByLabel("Email").fill("customer@resolveai.dev");
    await page.getByLabel("Password").fill("Demo1234!");
    await page.getByRole("button", { name: /sign in/i }).click();
    await expect(page).toHaveURL(/\/portal/, { timeout: 15000 });
  });

  test("customer creates a ticket", async ({ page }) => {
    await page.goto("/sign-in");
    await page.getByLabel("Email").fill("customer@resolveai.dev");
    await page.getByLabel("Password").fill("Demo1234!");
    await page.getByRole("button", { name: /sign in/i }).click();
    await expect(page).toHaveURL(/\/portal/, { timeout: 15000 });

    await page.goto("/portal/tickets/new");
    await page.getByLabel(/title/i).fill("Cannot log in to production dashboard");
    await page.getByLabel(/description/i).fill(
      "Production is unavailable and all users affected. Cannot log in since this morning."
    );
    const product = page.getByLabel(/product/i);
    if (await product.count()) {
      await product.fill("Core Platform");
    }
    await page.getByRole("button", { name: /continue|next|submit|create/i }).first().click();
  });

  test("engineer signs in to work queue", async ({ page }) => {
    await page.goto("/sign-in");
    await page.getByLabel("Email").fill("engineer@resolveai.dev");
    await page.getByLabel("Password").fill("Demo1234!");
    await page.getByRole("button", { name: /sign in/i }).click();
    await expect(page).toHaveURL(/\/engineer/, { timeout: 15000 });
  });

  test("manager signs in to operations", async ({ page }) => {
    await page.goto("/sign-in");
    await page.getByLabel("Email").fill("manager@resolveai.dev");
    await page.getByLabel("Password").fill("Demo1234!");
    await page.getByRole("button", { name: /sign in/i }).click();
    await expect(page).toHaveURL(/\/manager/, { timeout: 15000 });
  });

  test("admin signs in to admin area", async ({ page }) => {
    await page.goto("/sign-in");
    await page.getByLabel("Email").fill("admin@resolveai.dev");
    await page.getByLabel("Password").fill("Demo1234!");
    await page.getByRole("button", { name: /sign in/i }).click();
    await expect(page).toHaveURL(/\/admin/, { timeout: 15000 });
  });

  test("unauthorized customer cannot open admin", async ({ page }) => {
    await page.goto("/sign-in");
    await page.getByLabel("Email").fill("customer@resolveai.dev");
    await page.getByLabel("Password").fill("Demo1234!");
    await page.getByRole("button", { name: /sign in/i }).click();
    await expect(page).toHaveURL(/\/portal/, { timeout: 15000 });
    await page.goto("/admin/users");
    await expect(page).not.toHaveURL(/\/admin\/users/);
  });

  test("API health and OpenAPI are reachable", async ({ request }) => {
    const health = await request.get("http://localhost:8080/actuator/health");
    expect(health.ok()).toBeTruthy();
    const openapi = await request.get("http://localhost:8080/v3/api-docs");
    expect(openapi.ok()).toBeTruthy();
    void API;
  });
});
