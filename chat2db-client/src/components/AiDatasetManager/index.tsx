import React, { useState, useEffect } from 'react';
import { Modal, Form, Input, Table, Button, Space, message, Popconfirm, Select } from 'antd';
import { PlusOutlined, EditOutlined, DeleteOutlined } from '@ant-design/icons';
import aiDatasetService, { IAiDataset, ICreateAiDatasetRequest, IUpdateAiDatasetRequest } from '@/service/aiDataset';
import sqlService from '@/service/sql';
import connectionService from '@/service/connection';
import { buildTableLabel } from '@/utils/table';
import i18n from '@/i18n';
import styles from './index.less';

interface IProps {
  visible: boolean;
  onCancel: () => void;
  dataSourceId?: number;
  databaseName?: string;
  schemaName?: string;
  onDatasetCreated?: (dataset: IAiDataset) => void;
}

const AiDatasetManager: React.FC<IProps> = ({ 
  visible, 
  onCancel, 
  dataSourceId, 
  databaseName, 
  schemaName,
  onDatasetCreated 
}) => {
  const [form] = Form.useForm();
  const [datasets, setDatasets] = useState<IAiDataset[]>([]);
  const [loading, setLoading] = useState(false);
  const [tableOptions, setTableOptions] = useState<{ value: string; label: string }[]>([]);
  const [editingDataset, setEditingDataset] = useState<IAiDataset | null>(null);
  const [formVisible, setFormVisible] = useState(false);

  // 加载数据集列表
  const loadDatasets = async () => {
    if (!dataSourceId) return;
    
    console.log('AiDatasetManager: Loading datasets with params:', {
      dataSourceId,
      databaseName,
      schemaName,
    });
    
    try {
      setLoading(true);
      const result = await aiDatasetService.queryAiDatasetList({
        dataSourceId,
        databaseName,
        schemaName,
      });
      console.log('AiDatasetManager: Datasets loaded result:', result);
      console.log('AiDatasetManager: Number of datasets found:', Array.isArray(result) ? result.length : 0);
      
      if (Array.isArray(result)) {
        setDatasets(result);
      }
    } catch (error) {
      console.error('AiDatasetManager: Failed to load datasets:', error);
    } finally {
      setLoading(false);
    }
  };

  // 加载表列表 - 获取所有数据库的表
  const loadTables = async () => {
    if (!dataSourceId) {
      console.log('AiDatasetManager: No dataSourceId, skipping table loading');
      return;
    }
    
    console.log('AiDatasetManager: Loading tables with params:', { dataSourceId, databaseName, schemaName });
    
    try {
      // 统一加载所有数据库的表，确保都带库名前缀
      console.log('AiDatasetManager: Loading all databases and tables');
      const databases = await connectionService.getDatabaseList({ dataSourceId });
      console.log('AiDatasetManager: Found databases:', databases);
      let allTables: { value: string; label: string }[] = [];
      
      // 遍历每个数据库获取表
      for (const db of databases) {
        try {
          console.log(`AiDatasetManager: Loading tables from database: ${db.name}`);
          const tables = await sqlService.getAllTableList({
            dataSourceId,
            databaseName: db.name,
            schemaName: undefined,
          });
          console.log(`AiDatasetManager: Tables from ${db.name}:`, tables);
          if (tables) {
            const dbTables = tables.map(table => {
              const fullName = buildTableLabel(db.name, table.name);
              console.log(`Building table option: ${table.name} -> ${fullName}`);
              return {
                value: fullName,
                label: fullName,
              };
            });
            allTables = [...allTables, ...dbTables];
          }
        } catch (error) {
          console.warn(`AiDatasetManager: Failed to load tables from database ${db.name}:`, error);
        }
      }
      console.log('AiDatasetManager: All tables loaded:', allTables);
      console.log('AiDatasetManager: Sample table option:', allTables[0]);
      setTableOptions(allTables);
      // 调试用：暴露到window对象
      (window as any).tableOptions = allTables;
    } catch (error) {
      console.error('AiDatasetManager: Failed to load tables:', error);
    }
  };

  useEffect(() => {
    if (visible) {
      loadDatasets();
      loadTables();
    }
  }, [visible, dataSourceId]);

  // 创建或更新数据集
  const handleSubmit = async (values: any) => {
    try {
      if (editingDataset) {
        // 更新
        const updateRequest: IUpdateAiDatasetRequest = {
          id: editingDataset.id!,
          name: values.name,
          description: values.description,
          tableNames: values.tableNames,
        };
        await aiDatasetService.updateAiDataset(updateRequest);
        message.success('数据集更新成功');
      } else {
        // 创建
        const createRequest: ICreateAiDatasetRequest = {
          name: values.name,
          description: values.description,
          dataSourceId: dataSourceId!,
          databaseName,
          schemaName,
          tableNames: values.tableNames,
        };
        console.log('AiDatasetManager: Creating dataset with params:', createRequest);
        const newId = await aiDatasetService.createAiDataset(createRequest);
        if (onDatasetCreated && newId) {
          const newDataset: IAiDataset = {
            id: newId,
            name: values.name,
            description: values.description,
            dataSourceId: dataSourceId!,
            databaseName,
            schemaName,
            tableNames: values.tableNames,
            tableCount: values.tableNames?.length || 0,
          };
          onDatasetCreated(newDataset);
        }
        message.success('数据集创建成功');
      }
      
      form.resetFields();
      setEditingDataset(null);
      setFormVisible(false);
      loadDatasets();
    } catch (error) {
      console.error('Dataset operation failed:', error);
      message.error(editingDataset ? '数据集更新失败' : `数据集创建失败: ${error}`);
    }
  };

  // 删除数据集
  const handleDelete = async (id: number) => {
    try {
      await aiDatasetService.deleteAiDataset({ id });
      message.success('数据集删除成功');
      loadDatasets();
    } catch (error) {
      message.error('数据集删除失败');
    }
  };

  // 编辑数据集
  const handleEdit = async (dataset: IAiDataset) => {
    try {
      // 获取数据集详情（包含表名列表）
      const detail = await aiDatasetService.getAiDataset({ id: dataset.id! });
      if (detail) {
        setEditingDataset(detail);
        // 强制重新加载表列表，确保编辑时也有库名
        await loadTables();
        form.setFieldsValue({
          name: detail.name,
          description: detail.description,
          tableNames: detail.tableNames,
        });
        setFormVisible(true);
      }
    } catch (error) {
      message.error('获取数据集详情失败');
    }
  };

  // 新建数据集
  const handleCreate = async () => {
    setEditingDataset(null);
    form.resetFields();
    // 强制重新加载表列表，确保新建时也有库名
    await loadTables();
    setFormVisible(true);
  };

  const columns = [
    {
      title: '数据集名称',
      dataIndex: 'name',
      key: 'name',
    },
    {
      title: '描述',
      dataIndex: 'description',
      key: 'description',
      render: (text: string) => text || '-',
    },
    {
      title: '表数量',
      dataIndex: 'tableCount',
      key: 'tableCount',
      render: (count: number) => count || 0,
    },
    {
      title: '创建时间',
      dataIndex: 'gmtCreate',
      key: 'gmtCreate',
      render: (text: string) => text ? new Date(text).toLocaleString() : '-',
    },
    {
      title: '操作',
      key: 'action',
      render: (_, record: IAiDataset) => (
        <Space size="middle">
          <Button
            type="text"
            icon={<EditOutlined />}
            onClick={() => handleEdit(record)}
          >
            编辑
          </Button>
          <Popconfirm
            title="确定要删除这个数据集吗？"
            onConfirm={() => handleDelete(record.id!)}
            okText="确定"
            cancelText="取消"
          >
            <Button
              type="text"
              danger
              icon={<DeleteOutlined />}
            >
              删除
            </Button>
          </Popconfirm>
        </Space>
      ),
    },
  ];

  return (
    <>
      <Modal
        title="AI数据集管理"
        open={visible}
        onCancel={onCancel}
        width={800}
        footer={[
          <Button key="close" onClick={onCancel}>
            关闭
          </Button>,
          <Button key="create" type="primary" icon={<PlusOutlined />} onClick={handleCreate}>
            新建数据集
          </Button>,
        ]}
      >
        <Table
          columns={columns}
          dataSource={datasets}
          rowKey="id"
          loading={loading}
          pagination={{
            pageSize: 10,
            showSizeChanger: false,
          }}
        />
      </Modal>

      <Modal
        title={editingDataset ? '编辑数据集' : '新建数据集'}
        open={formVisible}
        onCancel={() => {
          setFormVisible(false);
          setEditingDataset(null);
          form.resetFields();
        }}
        onOk={() => form.submit()}
        okText="确定"
        cancelText="取消"
      >
        <Form
          form={form}
          layout="vertical"
          onFinish={handleSubmit}
        >
          <Form.Item
            name="name"
            label="数据集名称"
            rules={[{ required: true, message: '请输入数据集名称' }]}
          >
            <Input placeholder="请输入数据集名称" />
          </Form.Item>
          
          <Form.Item
            name="description"
            label="描述"
          >
            <Input.TextArea rows={3} placeholder="请输入数据集描述" />
          </Form.Item>
          
          <Form.Item
            name="tableNames"
            label="选择表"
            rules={[{ required: true, message: '请至少选择一张表' }]}
          >
            <Select
              mode="multiple"
              placeholder="请选择要包含在数据集中的表"
              options={tableOptions}
              showSearch
              filterOption={(input, option) =>
                (option?.label ?? '').toLowerCase().includes(input.toLowerCase())
              }
            />
          </Form.Item>
        </Form>
      </Modal>
    </>
  );
};

export default AiDatasetManager;
