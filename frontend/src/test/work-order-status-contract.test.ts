import { describe, expect, it } from 'vitest';
import { workOrderStatusCodes } from '../api/contract';
import { workOrders } from '../mocks/data';
import { workOrderStatusLabel } from '../ui/labels';

describe('work-order status contract', () => {
  it('exposes exactly the eight canonical statuses to the frontend', () => {
    expect(workOrderStatusCodes).toEqual([
      'DRAFT', 'ASSIGNED', 'ACCEPTED', 'IN_PROGRESS',
      'COMPLETED', 'REJECTED', 'REROUTED', 'CANCELLED',
    ]);
    expect(workOrderStatusCodes).not.toContain('CREATED');
    expect(workOrderStatusCodes).not.toContain('PROCESSING');
  });

  it('keeps mock work orders and display labels inside the canonical contract', () => {
    expect(workOrders.every((workOrder) => workOrderStatusCodes.includes(workOrder.statusCode))).toBe(true);
    expect(workOrderStatusCodes.map(workOrderStatusLabel)).not.toContain('CREATED');
    expect(workOrderStatusCodes.map(workOrderStatusLabel)).not.toContain('PROCESSING');
  });
});
