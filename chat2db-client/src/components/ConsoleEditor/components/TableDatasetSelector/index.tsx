import React, { useState, useEffect } from 'react';
import { Select, Radio, Space, Button, Divider } from 'antd';
import { DatabaseOutlined, SettingOutlined } from '@ant-design/icons';
import aiDatasetService, { IAiDataset } from '@/service/aiDataset';
import AiDatasetManager from '@/components/AiDatasetManager';
import i18n from '@/i18n/';
import styles from './index.less';

export const enum SelectionType {
  TABLES = 'tables',
  DATASET = 'dataset',
}

interface IProps {
  tables?: string[];
  selectedTables?: string[];
  dataSourceId?: number;
  databaseName?: string;
  schemaName?: string;
  onSelectTables?: (tables: string[]) => void;
}

const TableDatasetSelector: React.FC<IProps> = ({
  tables,
  selectedTables,
  dataSourceId,
  databaseName,
  schemaName,
  onSelectTables,
}) => {
  const [selectionType, setSelectionType] = useState<SelectionType>(SelectionType.TABLES);
  const [datasets, setDatasets] = useState<IAiDataset[]>([]);
  const [selectedDatasetId, setSelectedDatasetId] = useState<number | undefined>();
  const [showDatasetManager, setShowDatasetManager] = useState(false);

  // 加载数据集列表
  const loadDatasets = async () => {
    if (!dataSourceId) return;
    
    try {
      const result = await aiDatasetService.queryAiDatasetList({
        dataSourceId,
        databaseName,
        schemaName,
      });
      if (Array.isArray(result)) {
        setDatasets(result);
      }
    } catch (error) {
      console.error('Failed to load datasets:', error);
    }
  };

  useEffect(() => {
    loadDatasets();
  }, [dataSourceId, databaseName, schemaName]);

  // 选择数据集时获取对应的表列表
  const handleDatasetChange = async (datasetId: number) => {
    setSelectedDatasetId(datasetId);
    
    try {
      const tables = await aiDatasetService.getDatasetTables({ datasetId });
      if (Array.isArray(tables)) {
        onSelectTables?.(tables);
      }
    } catch (error) {
      console.error('Failed to get dataset tables:', error);
    }
  };

  // 切换选择类型
  const handleSelectionTypeChange = (type: SelectionType) => {
    setSelectionType(type);
    
    if (type === SelectionType.TABLES) {
      setSelectedDatasetId(undefined);
      // 保持当前选择的表
    } else {
      // 清空表选择
      onSelectTables?.([]);
      setSelectedDatasetId(undefined);
    }
  };

  const tableOptions = (tables || []).map((t) => ({ value: t, label: t }));
  const datasetOptions = datasets.map(dataset => ({
    value: dataset.id!,
    label: `${dataset.name} (${dataset.tableCount || 0}张表)`,
  }));

  const handleDatasetCreated = (dataset: IAiDataset) => {
    loadDatasets();
    setShowDatasetManager(false);
    // 自动选择新创建的数据集
    setSelectionType(SelectionType.DATASET);
    handleDatasetChange(dataset.id!);
  };

  return (
    <div className={styles.tableDatasetSelector}>
      <Radio.Group
        value={selectionType}
        onChange={(e) => handleSelectionTypeChange(e.target.value)}
        style={{ marginBottom: '12px' }}
      >
        <Space direction="horizontal">
          <Radio value={SelectionType.TABLES}>
            <DatabaseOutlined /> 选择表
          </Radio>
          <Radio value={SelectionType.DATASET}>
            <DatabaseOutlined /> 选择数据集
          </Radio>
        </Space>
      </Radio.Group>

      {selectionType === SelectionType.TABLES && (
        <>
          <div className={styles.selectorTips}>
            {i18n('chat.input.remain.tooltip')}
          </div>
          <Select
            showSearch
            mode="multiple"
            allowClear
            options={tableOptions}
            placeholder={i18n('chat.input.tableSelect.placeholder')}
            value={selectedTables}
            onChange={(v) => {
              onSelectTables?.(v);
            }}
            style={{ width: '100%' }}
          />
        </>
      )}

      {selectionType === SelectionType.DATASET && (
        <>
          <div className={styles.selectorTips}>
            选择一个AI数据集，将使用数据集中的所有表
          </div>
          <div className={styles.datasetSelector}>
            <Select
              showSearch
              allowClear
              options={datasetOptions}
              placeholder="请选择AI数据集"
              value={selectedDatasetId}
              onChange={handleDatasetChange}
              style={{ flex: 1 }}
              filterOption={(input, option) =>
                (option?.label ?? '').toLowerCase().includes(input.toLowerCase())
              }
            />
            <Button
              type="text"
              icon={<SettingOutlined />}
              onClick={() => setShowDatasetManager(true)}
              title="管理数据集"
              style={{ marginLeft: '8px' }}
            />
          </div>
          
          {selectedDatasetId && (
            <div className={styles.selectedDatasetInfo}>
              已选择数据集: {datasets.find(d => d.id === selectedDatasetId)?.name}
              （包含 {datasets.find(d => d.id === selectedDatasetId)?.tableCount || 0} 张表）
            </div>
          )}
        </>
      )}

      <AiDatasetManager
        visible={showDatasetManager}
        onCancel={() => setShowDatasetManager(false)}
        dataSourceId={dataSourceId}
        databaseName={databaseName}
        schemaName={schemaName}
        onDatasetCreated={handleDatasetCreated}
      />
    </div>
  );
};

export default TableDatasetSelector;
