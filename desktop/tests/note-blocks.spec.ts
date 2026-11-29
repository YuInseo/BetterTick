import { test, expect } from "@playwright/test";
test("Android note cells can be edited on PC without losing linked charts", async ({
  page,
}) => {
  await page.addInitScript(() => {
    const key = "bettertick.desktop.data.v1.local.tasks";
    if (!localStorage.getItem(key))
      localStorage.setItem(
        key,
        JSON.stringify([
          {
            id: "fish",
            title: "물고기 도감",
            listId: "",
            isCompleted: false,
            priority: 0,
            memos: [
              {
                id: "db",
                kind: "database",
                text: "강 물고기",
                grid: {
                  columns: [
                    { id: "name", name: "이름", type: "text" },
                    { id: "v", name: "수량", type: "number" },
                  ],
                  rows: [{ id: "r", values: { name: "배스", v: "2" } }],
                },
              },
              {
                id: "c",
                kind: "chart",
                sourceId: "db",
                view: { chart: "number", metric: "v" },
              },
            ],
          },
        ]),
      );
  });
  await page.goto("/");
  await page.locator(".nav-item").filter({ hasText: "전체" }).first().click();
  await page.locator(".task-body").filter({ hasText: "물고기 도감" }).click();
  await page
    .getByRole("textbox", { name: "수량", exact: true })
    .first()
    .fill("7");
  await page
    .getByRole("textbox", { name: "수량", exact: true })
    .first()
    .press("Tab");
  await expect(page.locator(".note-chart strong")).toHaveText("7");
  await page.reload();
  await page.locator(".nav-item").filter({ hasText: "전체" }).first().click();
  await page.locator(".task-body").filter({ hasText: "물고기 도감" }).click();
  await expect(page.locator(".note-chart strong")).toHaveText("7");
});
