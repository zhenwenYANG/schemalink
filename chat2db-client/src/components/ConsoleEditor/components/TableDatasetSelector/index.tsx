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
  onSelectionModeChange?: (mode: SelectionType, isDatasetMode: boolean) => void;
  onDatasetChange?: (datasetId?: number) => void;
}

const TableDatasetSelector: React.FC<IProps> = ({
  tables,
  selectedTables,
  dataSourceId,
  databaseName,
  schemaName,
  onSelectTables,
  onSelectionModeChange,
  onDatasetChange,
}) => {
  const [selectionType, setSelectionType] = useState<SelectionType>(SelectionType.TABLES);
  const [datasets, setDatasets] = useState<IAiDataset[]>([]);
  const [selectedDatasetId, setSelectedDatasetId] = useState<number | undefined>();
  const [showDatasetManager, setShowDatasetManager] = useState(false);

  // 加载数据集列表
  const loadDatasets = async () => {
    if (!dataSourceId) return;
    
    // 直接只按数据源过滤，显示该数据源下的所有数据集
    const queryParams = { dataSourceId };
      
    console.log('TableDatasetSelector: Loading ALL datasets for dataSource:', dataSourceId);
    
    try {
      const result = await aiDatasetService.queryAiDatasetList(queryParams);
      
      console.log('TableDatasetSelector: Datasets loaded result:', result);
      console.log('TableDatasetSelector: Number of datasets found:', Array.isArray(result) ? result.length : 0);
      
      if (Array.isArray(result)) {
        setDatasets(result);
        result.forEach((dataset, index) => {
          console.log(`TableDatasetSelector: Dataset ${index + 1}:`, {
            id: dataset.id,
            name: dataset.name,
            dataSourceId: dataset.dataSourceId,
            databaseName: dataset.databaseName,
            schemaName: dataset.schemaName,
          });
        });
      }
    } catch (error) {
      console.error('TableDatasetSelector: Failed to load datasets:', error);
    }
  };

  useEffect(() => {
    loadDatasets();
  }, [dataSourceId]); // 只依赖dataSourceId，忽略数据库和Schema的变化

  // 选择数据集时获取对应的表列表
  const handleDatasetChange = async (datasetId: number) => {
    setSelectedDatasetId(datasetId);
    
    try {
      // 获取数据集表列表（可能是跨库的）
      const tables = await aiDatasetService.getDatasetTables({ datasetId });
      console.log('TableDatasetSelector: Dataset tables (may cross databases):', tables);
      
      if (Array.isArray(tables)) {
        onSelectTables?.(tables);
        console.log('TableDatasetSelector: Set selected dataset tables for AI chat:', tables);
        
        // 通知父组件进入数据集模式
        onSelectionModeChange?.(SelectionType.DATASET, true);
        
        // 通知父组件选中的数据集ID
        onDatasetChange?.(datasetId);
      }
    } catch (error) {
      console.error('TableDatasetSelector: Failed to get dataset tables:', error);
    }
  };

  // 切换选择类型
  const handleSelectionTypeChange = (type: SelectionType) => {
    setSelectionType(type);
    
    if (type === SelectionType.TABLES) {
      // 切换到手动选表模式：清除数据集选择，保留当前表选择，恢复数据库选择功能
      setSelectedDatasetId(undefined);
      console.log('TableDatasetSelector: Switched to manual table selection mode');
      
      // 通知父组件进入手动选表模式
      onSelectionModeChange?.(SelectionType.TABLES, false);
      
      // 清除数据集ID
      onDatasetChange?.(undefined);
    } else {
      // 切换到数据集模式：清空所有表选择，等待用户选择数据集
      onSelectTables?.([]);
      setSelectedDatasetId(undefined);
      
      // 清除数据集ID
      onDatasetChange?.(undefined);
      console.log('TableDatasetSelector: Switched to dataset selection mode, cleared all tables');
      
      // 通知父组件进入数据集模式（暂时的，等选择具体数据集后再确认）
      onSelectionModeChange?.(SelectionType.DATASET, false);
    }
  };

  const tableOptions = (tables || []).map((t) => ({ value: t, label: t }));
  const datasetOptions = datasets.map(dataset => {
    // 在标签中包含数据库信息，便于区分
    const locationInfo = dataset.databaseName 
      ? ` [${dataset.databaseName}${dataset.schemaName ? '.' + dataset.schemaName : ''}]`
      : '';
    return {
      value: dataset.id!,
      label: `${dataset.name}${locationInfo} (${dataset.tableCount || 0}张表)`,
    };
  });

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
              onDropdownVisibleChange={(open) => {
                if (open) {
                  // 每次打开下拉框时重新加载数据集列表
                  loadDatasets();
                }
              }}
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
