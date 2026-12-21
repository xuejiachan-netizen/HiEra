import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import StatusTag from '@/components/payment/StatusTag.vue'

describe('StatusTag', () => {
  it('renders the Chinese label for a known status', () => {
    const wrapper = mount(StatusTag, { props: { status: 'AWAITING_APPROVAL' } })
    expect(wrapper.text()).toContain('待审批')
  })

  it('renders a success tag for SUCCEEDED', () => {
    const wrapper = mount(StatusTag, { props: { status: 'SUCCEEDED' } })
    expect(wrapper.text()).toContain('已成功')
    expect(wrapper.classes().join(' ')).toContain('success')
  })

  it('falls back to the raw status for unknown values', () => {
    const wrapper = mount(StatusTag, { props: { status: 'UNKNOWN' as never } })
    expect(wrapper.text()).toContain('UNKNOWN')
  })
})
